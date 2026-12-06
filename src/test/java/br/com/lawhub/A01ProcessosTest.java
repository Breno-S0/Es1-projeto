package br.com.lawhub;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.dto.ResultadoSincronizacaoDTO;
import br.com.lawhub.model.MovimentacaoProcessual;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.FaseProcesso;
import br.com.lawhub.model.enums.ModoDataJud;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class A01ProcessosTest {

    @TempDir
    Path tempDir;

    private LawhubApp app;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        AppConfig config = new AppConfig(
                tempDir.resolve("test-a01.db"),
                tempDir.resolve("storage-a01"),
                key,
                ModoDataJud.SIMULADO
        );
        app = new LawhubApp(config, true);
    }

    @AfterEach
    void tearDown() {
        if (app != null) {
            app.stop();
        }
    }

    @Test
    @DisplayName("A.01 - Deve listar apenas processos em andamento vinculados ao advogado e diferenciar arquivados")
    void deveListarSomenteProcessosEmAndamentoDoAdvogado() {
        Usuario mariana = app.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
        List<Processo> emAndamento = app.getProcessoController().listarProcessosAdvogado(mariana.getId());

        assertEquals(3, emAndamento.size());
        assertTrue(emAndamento.stream().allMatch(Processo::isEmAndamento));
        assertTrue(emAndamento.stream().noneMatch(p -> p.getFaseAtual() == FaseProcesso.ARQUIVADO));

        List<Processo> arquivados = app.getProcessoController()
                .listarProcessosFiltrados(mariana.getId(), "ARQUIVADO", null);
        assertEquals(1, arquivados.size());
        assertEquals(FaseProcesso.ARQUIVADO, arquivados.get(0).getFaseAtual());
    }

    @Test
    @DisplayName("A.01 - Deve impedir que um advogado visualize detalhes ou movimentações de processo de outra equipe")
    void deveBloquearAcessoAProcessoDeTerceiros() {
        Usuario mariana = app.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
        Usuario rafael = app.getUsuarioDAO().buscarPorEmailOuUsername("rafael.costa");

        Processo procExclusivoRafael = app.getProcessoController().listarProcessosAdvogado(rafael.getId()).stream()
                .filter(p -> p.getNumeroCNJ().startsWith("0010452"))
                .findFirst()
                .orElseThrow();

        assertThrows(SecurityException.class, () ->
                app.getProcessoController().obterDetalhesProcesso(procExclusivoRafael.getId(), mariana.getId()));
        assertThrows(SecurityException.class, () ->
                app.getProcessoController().obterMovimentacoesProcesso(procExclusivoRafael.getId(), mariana.getId()));
    }

    @Test
    @DisplayName("A.01 - Deve retornar lista vazia para advogada sem processos em andamento (Fluxo Alternativo 1)")
    void deveRetornarVazioQuandoSemProcessosVinculados() {
        Usuario camila = app.getUsuarioDAO().buscarPorEmailOuUsername("camila.rocha");
        List<Processo> processos = app.getProcessoController().listarProcessosAdvogado(camila.getId());
        assertTrue(processos.isEmpty());
    }

    @Test
    @DisplayName("A.01 - Deve sincronizar movimentações sem duplicatas e preservar dados locais em caso de falha do DataJud")
    void deveSincronizarSemDuplicatasETratarIndisponibilidadeDataJud() {
        Usuario mariana = app.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
        List<Processo> processos = app.getProcessoController().listarProcessosAdvogado(mariana.getId());
        Processo p1 = processos.stream().filter(p -> p.getNumeroCNJ().startsWith("1004521")).findFirst().orElseThrow();

        // 1ª sincronização insere nova movimentação simulada
        ResultadoSincronizacaoDTO sync1 = app.getProcessoController().sincronizarMovimentacoesDetalhado(processos, false);
        assertTrue(sync1.isSincronizado());
        List<MovimentacaoProcessual> movsAposSync1 = app.getProcessoController()
                .obterMovimentacoesProcesso(p1.getId(), mariana.getId());
        assertFalse(movsAposSync1.isEmpty());

        // 2ª sincronização idempotente: zero duplicatas inseridas
        ResultadoSincronizacaoDTO sync2 = app.getProcessoController().sincronizarMovimentacoesDetalhado(processos, false);
        assertTrue(sync2.isSincronizado());
        assertEquals(0, sync2.getNovasMovimentacoes());
        assertEquals(movsAposSync1.size(),
                app.getProcessoController().obterMovimentacoesProcesso(p1.getId(), mariana.getId()).size());

        // Simula indisponibilidade externa (Fluxo Alternativo 2)
        app.getAppConfig().setModoDataJud(ModoDataJud.INDISPONIVEL);
        ResultadoSincronizacaoDTO syncFalha = app.getProcessoController().sincronizarMovimentacoesDetalhado(processos, false);
        assertFalse(syncFalha.isSincronizado());
        assertNotNull(syncFalha.getMensagemAviso());
        assertTrue(syncFalha.getMensagemAviso().toLowerCase().contains("desatualizados"));

        // Confirma preservação integral dos dados no SQLite
        List<MovimentacaoProcessual> movsPreservadas = app.getProcessoController()
                .obterMovimentacoesProcesso(p1.getId(), mariana.getId());
        assertEquals(movsAposSync1.size(), movsPreservadas.size());
    }
}
