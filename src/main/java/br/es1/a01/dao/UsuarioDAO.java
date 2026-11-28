package br.es1.a01.dao;

import br.es1.a01.model.TipoPerfil;
import br.es1.a01.model.Usuario;

import java.util.List;
import java.util.Optional;

/**
 * Interface DAO responsável pelo acesso a dados da entidade {@link Usuario}
 * e verificação de vínculo de autorização com processos.
 */
public interface UsuarioDAO {
    Optional<Usuario> buscarPorId(Long idUsuario);

    boolean possuiAcessoProcesso(Long idUsuario, Long idProcesso);

    List<Usuario> listarPorPerfil(TipoPerfil perfil);

    Long inserir(Usuario usuario);
}
