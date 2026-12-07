package br.com.lawhub.dto;

import br.com.lawhub.model.enums.TipoPerfil;

public class ResultadoLoginDTO {
    private boolean autenticado;
    private String rotaDestino;
    private String tokenSessao;
    private String csrfToken;
    private TipoPerfil perfilUsuario;
    private String mensagemErro;
    private boolean erroIdentificadorVazio;
    private boolean erroSenhaVazia;
    private boolean contaBloqueada;

    public ResultadoLoginDTO() {
    }

    public static ResultadoLoginDTO sucesso(String rotaDestino, String tokenSessao, String csrfToken, TipoPerfil perfil) {
        ResultadoLoginDTO dto = new ResultadoLoginDTO();
        dto.autenticado = true;
        dto.rotaDestino = rotaDestino;
        dto.tokenSessao = tokenSessao;
        dto.csrfToken = csrfToken;
        dto.perfilUsuario = perfil;
        return dto;
    }

    public static ResultadoLoginDTO camposObrigatorios(boolean identificadorVazio, boolean senhaVazia) {
        ResultadoLoginDTO dto = new ResultadoLoginDTO();
        dto.autenticado = false;
        dto.erroIdentificadorVazio = identificadorVazio;
        dto.erroSenhaVazia = senhaVazia;
        dto.mensagemErro = "Campo obrigatório";
        return dto;
    }

    public static ResultadoLoginDTO credenciaisInvalidas() {
        ResultadoLoginDTO dto = new ResultadoLoginDTO();
        dto.autenticado = false;
        dto.mensagemErro = "Usuário ou senha inválidos";
        return dto;
    }

    public static ResultadoLoginDTO acessoBloqueado() {
        ResultadoLoginDTO dto = new ResultadoLoginDTO();
        dto.autenticado = false;
        dto.contaBloqueada = true;
        dto.mensagemErro = "Acesso bloqueado: perfil inativo. Entre em contato com a administração.";
        return dto;
    }

    public boolean isAutenticado() { return autenticado; }
    public String getRotaDestino() { return rotaDestino; }
    public String getTokenSessao() { return tokenSessao; }
    public String getCsrfToken() { return csrfToken; }
    public TipoPerfil getPerfilUsuario() { return perfilUsuario; }
    public String getMensagemErro() { return mensagemErro; }
    public boolean isErroIdentificadorVazio() { return erroIdentificadorVazio; }
    public boolean isErroSenhaVazia() { return erroSenhaVazia; }
    public boolean isContaBloqueada() { return contaBloqueada; }
}
