package br.com.lawhub;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.dto.ResultadoLoginDTO;
import br.com.lawhub.model.enums.ModoDataJud;
import br.com.lawhub.model.enums.TipoPerfil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class U01AutenticacaoTest {

    @TempDir
    Path tempDir;

    private LawhubApp app;
    private String baseUrl;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        AppConfig config = new AppConfig(
                tempDir.resolve("test-u01.db"),
                tempDir.resolve("storage-u01"),
                key,
                ModoDataJud.SIMULADO
        );
        app = new LawhubApp(config, true).start(0);
        baseUrl = "http://localhost:" + app.port();
    }

    @AfterEach
    void tearDown() {
        if (app != null) {
            app.stop();
        }
    }

    @Test
    @DisplayName("U.01 - Deve autenticar os cinco perfis por username ou e-mail e redirecionar para a rota correta")
    void deveAutenticarCincoPerfisERedirecionar() {
        var controller = app.getAutenticacaoController();

        ResultadoLoginDTO resAdv = controller.autenticarUsuario("mariana.almeida", "Adv@2026");
        assertTrue(resAdv.isAutenticado());
        assertEquals(TipoPerfil.ADVOGADO, resAdv.getPerfilUsuario());
        assertEquals("/interno/processos", resAdv.getRotaDestino());

        ResultadoLoginDTO resCliEmail = controller.autenticarUsuario("carlos.mendes@cliente.demo.br", "Cliente@2026");
        assertTrue(resCliEmail.isAutenticado());
        assertEquals(TipoPerfil.CLIENTE, resCliEmail.getPerfilUsuario());
        assertEquals("/cliente/documentos", resCliEmail.getRotaDestino());

        ResultadoLoginDTO resEstag = controller.autenticarUsuario("lucas.ferreira", "Estag@2026");
        assertTrue(resEstag.isAutenticado());
        assertEquals("/interno/tarefas", resEstag.getRotaDestino());

        ResultadoLoginDTO resSec = controller.autenticarUsuario("patricia.lima", "Sec@2026");
        assertTrue(resSec.isAutenticado());
        assertEquals("/interno/secretaria", resSec.getRotaDestino());

        ResultadoLoginDTO resAdmin = controller.autenticarUsuario("admin@lawhub.demo.br", "Admin@2026");
        assertTrue(resAdmin.isAutenticado());
        assertEquals("/admin/painel", resAdmin.getRotaDestino());
    }

    @Test
    @DisplayName("U.01 - Deve rejeitar campos em branco e credenciais inválidas com mensagem genérica")
    void deveValidarCamposEmBrancoECredenciaisInvalidas() {
        var controller = app.getAutenticacaoController();

        ResultadoLoginDTO vazio = controller.autenticarUsuario(" ", "");
        assertFalse(vazio.isAutenticado());
        assertTrue(vazio.isErroIdentificadorVazio());
        assertTrue(vazio.isErroSenhaVazia());
        assertEquals("Campo obrigatório", vazio.getMensagemErro());

        ResultadoLoginDTO usuarioInexistente = controller.autenticarUsuario("nao.existe@lawhub.demo.br", "Qualquer@123");
        ResultadoLoginDTO senhaIncorreta = controller.autenticarUsuario("mariana.almeida", "SenhaErrada");

        assertFalse(usuarioInexistente.isAutenticado());
        assertFalse(senhaIncorreta.isAutenticado());
        assertEquals("Usuário ou senha inválidos", usuarioInexistente.getMensagemErro());
        assertEquals(usuarioInexistente.getMensagemErro(), senhaIncorreta.getMensagemErro());
    }

    @Test
    @DisplayName("U.01 - Deve impedir login de contas inativas ou bloqueadas com mensagem de acesso bloqueado")
    void deveBloquearContaInativaOuBloqueada() {
        var controller = app.getAutenticacaoController();

        ResultadoLoginDTO inativo = controller.autenticarUsuario("roberto.inativo", "Inativo@2026");
        assertFalse(inativo.isAutenticado());
        assertTrue(inativo.isContaBloqueada());
        assertTrue(inativo.getMensagemErro().toLowerCase().contains("acesso bloqueado"));

        ResultadoLoginDTO bloqueada = controller.autenticarUsuario("fernanda.bloqueada", "Bloq@2026");
        assertFalse(bloqueada.isAutenticado());
        assertTrue(bloqueada.isContaBloqueada());
        assertTrue(bloqueada.getMensagemErro().toLowerCase().contains("acesso bloqueado"));
    }

    @Test
    @DisplayName("U.01 - Deve proteger rotas contra acesso não autenticado, violação de perfil, ausência de CSRF e após logout")
    void deveProtegerRotasWebCsrfELogout() throws Exception {
        CookieManager cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient client = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        // 1. Acesso direto sem autenticação redireciona para /login
        HttpResponse<String> semLogin = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/interno/processos")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(303, semLogin.statusCode());
        assertEquals("/login", semLogin.headers().firstValue("Location").orElse(""));

        // 2. Login como Cliente
        String formLogin = "identificador=" + URLEncoder.encode("carlos.mendes", StandardCharsets.UTF_8)
                + "&senha=" + URLEncoder.encode("Cliente@2026", StandardCharsets.UTF_8);
        HttpResponse<String> respLogin = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(formLogin))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(303, respLogin.statusCode());
        assertEquals("/cliente/documentos", respLogin.headers().firstValue("Location").orElse(""));

        // 3. Cliente tentando acessar ambiente interno recebe 403 (RNG-5)
        HttpResponse<String> tentativaInterna = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/interno/processos")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(403, tentativaInterna.statusCode());

        // 4. Extrai CSRF do portal do cliente
        HttpResponse<String> portalHtml = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/cliente/documentos")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, portalHtml.statusCode());
        Matcher m = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"").matcher(portalHtml.body());
        assertTrue(m.find(), "Formulário deve conter token CSRF");
        String csrfToken = m.group(1);

        // 5. Logout sem CSRF falha com 403
        HttpResponse<String> logoutSemCsrf = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/logout"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(""))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(403, logoutSemCsrf.statusCode());

        // 6. Logout com CSRF válido encerra sessão e invalida acesso subsequente
        HttpResponse<String> logoutValido = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/logout"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("_csrf=" + URLEncoder.encode(csrfToken, StandardCharsets.UTF_8)))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(303, logoutValido.statusCode());

        HttpResponse<String> posLogout = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/cliente/documentos")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(303, posLogout.statusCode());
    }
}
