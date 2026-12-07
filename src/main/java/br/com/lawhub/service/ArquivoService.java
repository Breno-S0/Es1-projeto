package br.com.lawhub.service;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.dto.ArquivoUploadDTO;
import br.com.lawhub.dto.ResultadoEnvioDocumentoDTO;
import br.com.lawhub.model.Documento;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Serviço responsável pela validação real de formato/integridade de arquivos PDF
 * via assinatura binária e Apache PDFBox, e criptografia em repouso com AES-256-GCM.
 */
public class ArquivoService {
    private static final byte[] ASSINATURA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final int TAMANHO_IV_GCM = 12;
    private static final int TAMANHO_TAG_GCM_BITS = 128;

    private final AppConfig appConfig;
    private final SecureRandom secureRandom = new SecureRandom();

    public ArquivoService(AppConfig appConfig) {
        this.appConfig = appConfig;
        try {
            Files.createDirectories(appConfig.getStorageDir());
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível preparar diretório seguro de documentos: " + e.getMessage(), e);
        }
    }

    /**
     * Retorna 1 (válido), 2 (formato diferente de PDF), 3 (PDF corrompido), 4 (tamanho excedido) ou 6 (vazio).
     */
    public int validarFormatoPDF(List<ArquivoUploadDTO> arquivos) {
        if (arquivos == null || arquivos.isEmpty()) {
            return ResultadoEnvioDocumentoDTO.CODIGO_DADOS_INVALIDOS;
        }
        for (ArquivoUploadDTO arq : arquivos) {
            byte[] bytes = arq.getConteudo();
            if (bytes == null || bytes.length == 0) {
                return ResultadoEnvioDocumentoDTO.CODIGO_FORMATO_INVALIDO;
            }
            if (bytes.length > appConfig.getMaxUploadBytes()) {
                return ResultadoEnvioDocumentoDTO.CODIGO_TAMANHO_EXCEDIDO;
            }
            if (!possuiCabecalhoPdfReal(bytes)) {
                return ResultadoEnvioDocumentoDTO.CODIGO_FORMATO_INVALIDO;
            }
            if (!estruturaPdfIntegra(bytes)) {
                return ResultadoEnvioDocumentoDTO.CODIGO_PDF_CORROMPIDO;
            }
        }
        return ResultadoEnvioDocumentoDTO.CODIGO_SUCESSO;
    }

    public ArquivoCriptografado criptografarArquivo(ArquivoUploadDTO arquivo) {
        try {
            Files.createDirectories(appConfig.getStorageDir());
            byte[] iv = new byte[TAMANHO_IV_GCM];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(appConfig.getAesKeyBytes(), "AES");
            GCMParameterSpec gcmSpec = new GCMParameterSpec(TAMANHO_TAG_GCM_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec);

            byte[] cifrado = cipher.doFinal(arquivo.getConteudo());
            byte[] payloadArmazenado = new byte[iv.length + cifrado.length];
            System.arraycopy(iv, 0, payloadArmazenado, 0, iv.length);
            System.arraycopy(cifrado, 0, payloadArmazenado, iv.length, cifrado.length);

            String nomeSeguroDisco = UUID.randomUUID() + ".pdf.enc";
            Path destino = appConfig.getStorageDir().resolve(nomeSeguroDisco).normalize();
            if (!destino.startsWith(appConfig.getStorageDir().normalize())) {
                throw new SecurityException("Caminho de armazenamento inválido.");
            }
            Files.write(destino, payloadArmazenado);

            return new ArquivoCriptografado(
                    sanitizarNomeOriginal(arquivo.getNomeOriginal()),
                    nomeSeguroDisco,
                    Base64.getEncoder().encodeToString(iv),
                    calcularSha256Hex(arquivo.getConteudo()),
                    arquivo.getTamanhoBytes()
            );
        } catch (GeneralSecurityException | IOException e) {
            throw new IllegalStateException("Falha ao criptografar documento PDF com AES-256-GCM: " + e.getMessage(), e);
        }
    }

    public byte[] descriptografarArquivo(Documento documento) {
        if (documento == null || documento.getCaminhoCriptografado() == null) {
            throw new IllegalArgumentException("Documento sem arquivo criptografado associado.");
        }
        Path caminho = appConfig.getStorageDir().resolve(documento.getCaminhoCriptografado()).normalize();
        if (!caminho.startsWith(appConfig.getStorageDir().normalize()) || !Files.exists(caminho)) {
            throw new IllegalStateException("Arquivo criptografado não encontrado no armazenamento protegido.");
        }
        try {
            byte[] payload = Files.readAllBytes(caminho);
            if (payload.length <= TAMANHO_IV_GCM) {
                throw new IllegalStateException("Conteúdo criptografado inválido.");
            }
            byte[] iv = Arrays.copyOfRange(payload, 0, TAMANHO_IV_GCM);
            byte[] cifrado = Arrays.copyOfRange(payload, TAMANHO_IV_GCM, payload.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(appConfig.getAesKeyBytes(), "AES");
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAMANHO_TAG_GCM_BITS, iv));

            byte[] claro = cipher.doFinal(cifrado);
            if (documento.getHashSha256() != null && !documento.getHashSha256().isBlank()) {
                String hashAtual = calcularSha256Hex(claro);
                if (!hashAtual.equalsIgnoreCase(documento.getHashSha256())) {
                    throw new SecurityException("Falha na verificação de integridade SHA-256 do documento.");
                }
            }
            return claro;
        } catch (GeneralSecurityException | IOException e) {
            throw new IllegalStateException("Falha ao descriptografar documento PDF: " + e.getMessage(), e);
        }
    }

    public void descartarArquivosCriptografados(List<String> nomesNoDisco) {
        if (nomesNoDisco == null) {
            return;
        }
        for (String nome : nomesNoDisco) {
            try {
                Path p = appConfig.getStorageDir().resolve(nome).normalize();
                if (p.startsWith(appConfig.getStorageDir().normalize())) {
                    Files.deleteIfExists(p);
                }
            } catch (IOException ignored) {
            }
        }
    }

    private boolean possuiCabecalhoPdfReal(byte[] bytes) {
        if (bytes.length < ASSINATURA_PDF.length) {
            return false;
        }
        for (int i = 0; i < ASSINATURA_PDF.length; i++) {
            if (bytes[i] != ASSINATURA_PDF[i]) {
                return false;
            }
        }
        return true;
    }

    private boolean estruturaPdfIntegra(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.isEncrypted() || doc.getNumberOfPages() <= 0) {
                return false;
            }
            for (int i = 0; i < doc.getNumberOfPages(); i++) {
                if (doc.getPage(i) == null) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String sanitizarNomeOriginal(String nomeOriginal) {
        if (nomeOriginal == null || nomeOriginal.isBlank()) {
            return "documento.pdf";
        }
        String base = Path.of(nomeOriginal).getFileName().toString()
                .replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_")
                .trim();
        if (base.isEmpty()) {
            return "documento.pdf";
        }
        return base.toLowerCase().endsWith(".pdf") ? base : base + ".pdf";
    }

    private String calcularSha256Hex(byte[] dados) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(dados));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível na JVM.", e);
        }
    }

    public record ArquivoCriptografado(
            String nomeOriginalSanitizado,
            String nomeArquivoCriptografado,
            String ivBase64,
            String hashSha256,
            long tamanhoOriginalBytes
    ) {
    }
}
