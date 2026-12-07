package br.com.lawhub.model;

import java.time.LocalDateTime;

public class SessaoAcesso {
    private Long id;
    private Long usuarioId;
    private String token;
    private String csrfToken;
    private LocalDateTime dataHoraLogin;
    private LocalDateTime dataHoraExpiracao;
    private boolean ativa;

    public SessaoAcesso() {
    }

    public SessaoAcesso(Long id, Long usuarioId, String token, String csrfToken,
                        LocalDateTime dataHoraLogin, LocalDateTime dataHoraExpiracao, boolean ativa) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.token = token;
        this.csrfToken = csrfToken;
        this.dataHoraLogin = dataHoraLogin;
        this.dataHoraExpiracao = dataHoraExpiracao;
        this.ativa = ativa;
    }

    public boolean estaValida() {
        return ativa && dataHoraExpiracao != null && LocalDateTime.now().isBefore(dataHoraExpiracao);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getCsrfToken() { return csrfToken; }
    public void setCsrfToken(String csrfToken) { this.csrfToken = csrfToken; }

    public LocalDateTime getDataHoraLogin() { return dataHoraLogin; }
    public void setDataHoraLogin(LocalDateTime dataHoraLogin) { this.dataHoraLogin = dataHoraLogin; }

    public LocalDateTime getDataHoraExpiracao() { return dataHoraExpiracao; }
    public void setDataHoraExpiracao(LocalDateTime dataHoraExpiracao) { this.dataHoraExpiracao = dataHoraExpiracao; }

    public boolean isAtiva() { return ativa; }
    public void setAtiva(boolean ativa) { this.ativa = ativa; }
}
