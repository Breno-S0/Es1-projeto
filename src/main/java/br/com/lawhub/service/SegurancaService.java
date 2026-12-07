package br.com.lawhub.service;

import br.com.lawhub.model.SessaoAcesso;
import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public class SegurancaService {
    private static final int BCRYPT_ROUNDS = 10;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String hashFicticioTiming;

    public SegurancaService() {
        this.hashFicticioTiming = BCrypt.hashpw("senha-ficticia-mitigacao-timing", BCrypt.gensalt(BCRYPT_ROUNDS));
    }

    public String gerarHashSenha(String senhaPlana) {
        if (senhaPlana == null || senhaPlana.isBlank()) {
            throw new IllegalArgumentException("A senha não pode ser vazia.");
        }
        return BCrypt.hashpw(senhaPlana, BCrypt.gensalt(BCRYPT_ROUNDS));
    }

    public boolean verificarHashSenha(String senhaPlana, String hashArmazenado) {
        if (senhaPlana == null || hashArmazenado == null || hashArmazenado.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(senhaPlana, hashArmazenado);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public void executarVerificacaoFicticia(String senhaInformada) {
        BCrypt.checkpw(senhaInformada != null ? senhaInformada : "", hashFicticioTiming);
    }

    public String gerarTokenSessao() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String gerarTokenCsrf() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public boolean validarTokenCsrf(SessaoAcesso sessao, String tokenRecebido) {
        if (sessao == null || sessao.getCsrfToken() == null || tokenRecebido == null || tokenRecebido.isBlank()) {
            return false;
        }
        byte[] esperado = sessao.getCsrfToken().getBytes(StandardCharsets.UTF_8);
        byte[] recebido = tokenRecebido.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(esperado, recebido);
    }
}
