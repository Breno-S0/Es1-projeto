package br.com.lawhub.config;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Utilitário para geração determinística de documentos PDF fictícios válidos
 * (sem dados pessoais reais) e arquivos inválidos/corrompidos para testes da C.02.
 */
public final class GeradorPdfDemonstracao {

    private GeradorPdfDemonstracao() {
    }

    public static byte[] gerarPdfValido(String titulo, String subtitulo, String corpoLinha1, String corpoLinha2) {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDType1Font fonteTitulo = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font fonteTexto = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(fonteTitulo, 16);
                content.newLineAtOffset(56, 760);
                content.showText(titulo);

                content.setFont(fonteTexto, 11);
                content.newLineAtOffset(0, -24);
                content.showText(subtitulo);

                content.newLineAtOffset(0, -32);
                content.showText(corpoLinha1);

                content.newLineAtOffset(0, -18);
                content.showText(corpoLinha2);

                content.newLineAtOffset(0, -36);
                content.showText("Documento exclusivamente ficticio para demonstracao academica (UFSCar - ES1).");
                content.endText();
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao gerar PDF de demonstração: " + e.getMessage(), e);
        }
    }

    public static byte[] gerarPdfCorrompido() {
        String conteudoTruncado = "%PDF-1.7\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nCORROMPIDO_SEM_XREF_EOF";
        return conteudoTruncado.getBytes(StandardCharsets.US_ASCII);
    }

    public static void garantirArquivosDemonstracaoEmDisco() {
        try {
            Path pastaDemo = Paths.get("docs", "demonstracao", "arquivos-teste");
            Files.createDirectories(pastaDemo);

            Path pdfValido1 = pastaDemo.resolve("comprovante-residencia-ficticio.pdf");
            if (!Files.exists(pdfValido1)) {
                Files.write(pdfValido1, gerarPdfValido(
                        "LAWHUB - COMPROVANTE DE ENDERECO FICTICIO",
                        "Titular Ficticio: Carlos Eduardo Mendes",
                        "Endereco Demonstrativo: Av. Trabalhador Sao-carlense, 400 - Sao Carlos/SP",
                        "Referencia: Outubro/2026 - Codigo de Controle: DEMO-0001"
                ));
            }

            Path pdfValido2 = pastaDemo.resolve("laudo-vistoria-tecnica-ficticio.pdf");
            if (!Files.exists(pdfValido2)) {
                Files.write(pdfValido2, gerarPdfValido(
                        "LAWHUB - RELATORIO FOTOGRAFICO E VISTORIA FICTICIA",
                        "Processo Vinculado: 1004521-88.2025.8.26.0566",
                        "Parecer tecnico simulado sobre danos estruturais em imovel residencial.",
                        "Assinatura Tecnica Ficticia: Eng. Marcos Aurelio Demo - CREA FICTICIO 00000"
                ));
            }

            Path txtInvalido = pastaDemo.resolve("anotacao-formato-invalido.txt");
            if (!Files.exists(txtInvalido)) {
                Files.writeString(txtInvalido,
                        "Arquivo de texto comum para demonstrar a rejeicao de formatos diferentes de PDF na US C.02.\n",
                        StandardCharsets.UTF_8);
            }

            Path falsoPdf = pastaDemo.resolve("falso-pdf-extensao-adulterada.pdf");
            if (!Files.exists(falsoPdf)) {
                Files.writeString(falsoPdf,
                        "Este arquivo possui extensao .pdf, mas seu conteudo real e texto plano sem cabecalho PDF.\n",
                        StandardCharsets.UTF_8);
            }

            Path pdfCorrompido = pastaDemo.resolve("documento-pdf-corrompido.pdf");
            if (!Files.exists(pdfCorrompido)) {
                Files.write(pdfCorrompido, gerarPdfCorrompido());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao criar arquivos de teste de demonstração: " + e.getMessage(), e);
        }
    }
}
