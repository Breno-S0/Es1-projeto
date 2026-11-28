package br.es1.a01.model;

import java.util.Objects;

/**
 * Entidade de domínio Usuario.
 * Responsável apenas pelos dados do usuário; operações de persistência e autorização
 * ficam isoladas em {@code UsuarioDAO}.
 */
public class Usuario {
    private Long id;
    private String nome;
    private String email;
    private TipoPerfil tipoPerfil;
    private boolean ativo;

    public Usuario() {
    }

    public Usuario(Long id, String nome, String email, TipoPerfil tipoPerfil, boolean ativo) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.tipoPerfil = tipoPerfil;
        this.ativo = ativo;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public TipoPerfil getTipoPerfil() {
        return tipoPerfil;
    }

    public void setTipoPerfil(TipoPerfil tipoPerfil) {
        this.tipoPerfil = tipoPerfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public boolean isAdvogado() {
        return tipoPerfil == TipoPerfil.ADVOGADO;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Usuario usuario)) return false;
        return Objects.equals(id, usuario.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
