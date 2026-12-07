package br.com.lawhub.model;

import br.com.lawhub.model.enums.StatusConta;
import br.com.lawhub.model.enums.TipoPerfil;

import java.time.LocalDateTime;

public class Usuario {
    private Long id;
    private String username;
    private String nome;
    private String email;
    private String senhaHash;
    private TipoPerfil tipoPerfil;
    private StatusConta statusConta;
    private String cpfCnpj;
    private String telefone;
    private String numeroOAB;
    private String areaAtuacao;
    private Integer cargaHorariaSemanal;
    private LocalDateTime criadoEm;

    public Usuario() {
    }

    public Usuario(Long id, String username, String nome, String email, String senhaHash,
                   TipoPerfil tipoPerfil, StatusConta statusConta) {
        this.id = id;
        this.username = username;
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
        this.tipoPerfil = tipoPerfil;
        this.statusConta = statusConta;
        this.criadoEm = LocalDateTime.now();
    }

    public boolean isAtivo() {
        return statusConta == StatusConta.ATIVO;
    }

    public boolean possuiPerfilAutorizado(TipoPerfil... perfisPermitidos) {
        if (tipoPerfil == null || perfisPermitidos == null) {
            return false;
        }
        for (TipoPerfil perfil : perfisPermitidos) {
            if (this.tipoPerfil == perfil) {
                return true;
            }
        }
        return false;
    }

    public boolean podeReceberTarefa() {
        return isAtivo() && (tipoPerfil == TipoPerfil.ADVOGADO || tipoPerfil == TipoPerfil.ESTAGIARIO);
    }

    public String getIniciais() {
        if (nome == null || nome.isBlank()) {
            return "U";
        }
        String[] partes = nome.trim().split("\\s+");
        ListBuilder iniciais = new ListBuilder();
        for (String p : partes) {
            if (!p.equalsIgnoreCase("Dr.") && !p.equalsIgnoreCase("Dra.")
                    && !p.equalsIgnoreCase("de") && !p.equalsIgnoreCase("da")
                    && !p.equalsIgnoreCase("do") && !p.equalsIgnoreCase("dos")
                    && !p.isEmpty()) {
                iniciais.append(Character.toUpperCase(p.charAt(0)));
                if (iniciais.length() == 2) {
                    break;
                }
            }
        }
        return iniciais.length() > 0 ? iniciais.toString() : nome.substring(0, 1).toUpperCase();
    }

    private static class ListBuilder {
        private final StringBuilder sb = new StringBuilder();
        void append(char c) { sb.append(c); }
        int length() { return sb.length(); }
        @Override public String toString() { return sb.toString(); }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getSenhaHash() { return senhaHash; }
    public void setSenhaHash(String senhaHash) { this.senhaHash = senhaHash; }

    public TipoPerfil getTipoPerfil() { return tipoPerfil; }
    public void setTipoPerfil(TipoPerfil tipoPerfil) { this.tipoPerfil = tipoPerfil; }

    public StatusConta getStatusConta() { return statusConta; }
    public void setStatusConta(StatusConta statusConta) { this.statusConta = statusConta; }

    public String getCpfCnpj() { return cpfCnpj; }
    public void setCpfCnpj(String cpfCnpj) { this.cpfCnpj = cpfCnpj; }

    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }

    public String getNumeroOAB() { return numeroOAB; }
    public void setNumeroOAB(String numeroOAB) { this.numeroOAB = numeroOAB; }

    public String getAreaAtuacao() { return areaAtuacao; }
    public void setAreaAtuacao(String areaAtuacao) { this.areaAtuacao = areaAtuacao; }

    public Integer getCargaHorariaSemanal() { return cargaHorariaSemanal; }
    public void setCargaHorariaSemanal(Integer cargaHorariaSemanal) { this.cargaHorariaSemanal = cargaHorariaSemanal; }

    public LocalDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(LocalDateTime criadoEm) { this.criadoEm = criadoEm; }
}
