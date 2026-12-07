package br.com.lawhub.controller;

import br.com.lawhub.dao.SessaoAcessoDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.dto.ResultadoLoginDTO;
import br.com.lawhub.model.SessaoAcesso;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.StatusConta;
import br.com.lawhub.model.enums.TipoPerfil;
import br.com.lawhub.service.SegurancaService;

import java.time.LocalDateTime;

public class AutenticacaoController {
    private static final int HORAS_EXPIRACAO_SESSAO = 8;

    private final UsuarioDAO usuarioDAO;
    private final SessaoAcessoDAO sessaoAcessoDAO;
    private final SegurancaService segurancaService;

    public AutenticacaoController(UsuarioDAO usuarioDAO,
                                  SessaoAcessoDAO sessaoAcessoDAO,
                                  SegurancaService segurancaService) {
        this.usuarioDAO = usuarioDAO;
        this.sessaoAcessoDAO = sessaoAcessoDAO;
        this.segurancaService = segurancaService;
    }

    public ResultadoLoginDTO autenticarUsuario(String identificador, String senha) {
        boolean identificadorVazio = identificador == null || identificador.trim().isEmpty();
        boolean senhaVazia = senha == null || senha.isEmpty();

        if (identificadorVazio || senhaVazia) {
            return ResultadoLoginDTO.camposObrigatorios(identificadorVazio, senhaVazia);
        }

        Usuario usuario = usuarioDAO.buscarPorEmailOuUsername(identificador.trim());
        if (usuario == null) {
            segurancaService.executarVerificacaoFicticia(senha);
            return ResultadoLoginDTO.credenciaisInvalidas();
        }

        boolean senhaValida = segurancaService.verificarHashSenha(senha, usuario.getSenhaHash());
        if (!senhaValida) {
            return ResultadoLoginDTO.credenciaisInvalidas();
        }

        if (usuario.getStatusConta() != StatusConta.ATIVO) {
            return ResultadoLoginDTO.acessoBloqueado();
        }

        String tokenSessao = segurancaService.gerarTokenSessao();
        String csrfToken = segurancaService.gerarTokenCsrf();
        LocalDateTime expiracao = LocalDateTime.now().plusHours(HORAS_EXPIRACAO_SESSAO);

        sessaoAcessoDAO.registrarSessao(usuario.getId(), tokenSessao, csrfToken, expiracao);
        String rotaDestino = determinarRotaPerfil(usuario.getTipoPerfil());

        return ResultadoLoginDTO.sucesso(rotaDestino, tokenSessao, csrfToken, usuario.getTipoPerfil());
    }

    public String determinarRotaPerfil(TipoPerfil perfil) {
        if (perfil == null) {
            return "/login";
        }
        return switch (perfil) {
            case CLIENTE -> "/cliente/documentos";
            case ADVOGADO -> "/interno/processos";
            case ESTAGIARIO -> "/interno/tarefas";
            case SECRETARIO -> "/interno/secretaria";
            case ADMINISTRADOR -> "/admin/painel";
        };
    }

    public SessaoAcesso obterSessaoValida(String tokenSessao) {
        SessaoAcesso sessao = sessaoAcessoDAO.buscarPorTokenAtivo(tokenSessao);
        if (sessao == null) {
            return null;
        }
        if (!sessao.estaValida()) {
            sessaoAcessoDAO.encerrarSessao(tokenSessao);
            return null;
        }
        return sessao;
    }

    public Usuario obterUsuarioAutenticado(SessaoAcesso sessao) {
        if (sessao == null) {
            return null;
        }
        Usuario usuario = usuarioDAO.buscarPorId(sessao.getUsuarioId());
        if (usuario == null || usuario.getStatusConta() != StatusConta.ATIVO) {
            sessaoAcessoDAO.encerrarSessao(sessao.getToken());
            return null;
        }
        return usuario;
    }

    public void encerrarSessao(String tokenSessao) {
        sessaoAcessoDAO.encerrarSessao(tokenSessao);
    }
}
