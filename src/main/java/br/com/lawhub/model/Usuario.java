package br.com.lawhub.model;

public class Usuario {
    private Long id;
    private String nome;
    private String email;
    private TipoPerfil tipoPerfil;
    private boolean ativo;

    public Usuario(Long id, String nome, String email, TipoPerfil tipoPerfil, boolean ativo) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.tipoPerfil = tipoPerfil;
        this.ativo = ativo;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public TipoPerfil getTipoPerfil() { return tipoPerfil; }
    public boolean isAtivo() { return ativo; }

    @Override
    public String toString() {
        return "Usuario{id=%d, nome='%s', perfil=%s}".formatted(id, nome, tipoPerfil);
    }
}