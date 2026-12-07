package br.com.lawhub.config;

import br.com.lawhub.model.enums.ModoDataJud;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;

public class AppConfig {
    private final Properties properties = new Properties();
    private final Path dbPath;
    private final Path storageDir;
    private final byte[] aesKeyBytes;
    private final long maxUploadBytes;
    private final int serverPort;
    private final boolean sslEnabled;
    private final int sslPort;
    private final String sslKeystorePath;
    private final String sslKeystorePassword;
    private ModoDataJud modoDataJud;
    private final String dataJudBaseUrl;
    private final String dataJudTribunalPadrao;
    private final String dataJudApiKey;
    private final int dataJudTimeoutSeconds;

    public AppConfig() {
        carregarPropertiesLocais();

        this.serverPort = lerInteiro("LAWHUB_PORT", "lawhub.server.port", 7070);
        this.sslEnabled = Boolean.parseBoolean(lerTexto("LAWHUB_SSL_ENABLED", "lawhub.ssl.enabled", "false"));
        this.sslPort = lerInteiro("LAWHUB_SSL_PORT", "lawhub.ssl.port", 7443);
        this.sslKeystorePath = lerTexto("LAWHUB_KEYSTORE_PATH", "lawhub.ssl.keystore.path", "data/keys/lawhub-keystore.p12");
        this.sslKeystorePassword = lerTexto("LAWHUB_KEYSTORE_PASSWORD", "lawhub.ssl.keystore.password", "");

        this.dbPath = Paths.get(lerTexto("LAWHUB_DB_PATH", "lawhub.db.path", "data/lawhub.db"));
        this.storageDir = Paths.get(lerTexto("LAWHUB_STORAGE_DIR", "lawhub.storage.dir", "data/documentos_criptografados"));
        this.maxUploadBytes = Long.parseLong(lerTexto("LAWHUB_UPLOAD_MAX_BYTES", "lawhub.upload.max.bytes", "10485760"));

        String chaveArquivo = lerTexto("LAWHUB_CRYPTO_KEY_FILE", "lawhub.crypto.key.file", "data/keys/aes-master.key");
        this.aesKeyBytes = inicializarChaveCriptografica(System.getenv("LAWHUB_AES_KEY"), Paths.get(chaveArquivo));

        String modoStr = lerTexto("DATAJUD_MODO", "lawhub.datajud.modo", "SIMULADO").trim().toUpperCase();
        this.modoDataJud = converterModoDataJud(modoStr);
        this.dataJudBaseUrl = lerTexto("DATAJUD_BASE_URL", "lawhub.datajud.base.url", "https://api-publica.datajud.cnj.jus.br");
        this.dataJudTribunalPadrao = lerTexto("DATAJUD_TRIBUNAL", "lawhub.datajud.tribunal.padrao", "tjsp");
        this.dataJudApiKey = lerTexto("DATAJUD_API_KEY", "lawhub.datajud.api.key", "");
        this.dataJudTimeoutSeconds = lerInteiro("DATAJUD_TIMEOUT_SECONDS", "lawhub.datajud.timeout.seconds", 5);
    }

    public AppConfig(Path customDbPath, Path customStorageDir, byte[] customAesKey, ModoDataJud modoDataJud) {
        this.serverPort = 0;
        this.sslEnabled = false;
        this.sslPort = 0;
        this.sslKeystorePath = "";
        this.sslKeystorePassword = "";
        this.dbPath = customDbPath;
        this.storageDir = customStorageDir;
        this.aesKeyBytes = customAesKey.clone();
        this.maxUploadBytes = 10L * 1024 * 1024;
        this.modoDataJud = modoDataJud;
        this.dataJudBaseUrl = "https://api-publica.datajud.cnj.jus.br";
        this.dataJudTribunalPadrao = "tjsp";
        this.dataJudApiKey = "";
        this.dataJudTimeoutSeconds = 3;
    }

    private void carregarPropertiesLocais() {
        Path localConfig = Paths.get("config", "local.properties");
        if (Files.exists(localConfig)) {
            try (InputStream in = Files.newInputStream(localConfig)) {
                properties.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Falha ao ler config/local.properties: " + e.getMessage(), e);
            }
        }
    }

    private String lerTexto(String envVar, String propKey, String valorPadrao) {
        String sysProp = System.getProperty(propKey);
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp;
        }
        String env = System.getenv(envVar);
        if (env != null && !env.isBlank()) {
            return env;
        }
        String prop = properties.getProperty(propKey);
        if (prop != null && !prop.isBlank()) {
            return prop;
        }
        return valorPadrao;
    }

    private int lerInteiro(String envVar, String propKey, int padrao) {
        try {
            return Integer.parseInt(lerTexto(envVar, propKey, String.valueOf(padrao)).trim());
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    private ModoDataJud converterModoDataJud(String valor) {
        try {
            return ModoDataJud.valueOf(valor);
        } catch (IllegalArgumentException e) {
            return ModoDataJud.SIMULADO;
        }
    }

    private byte[] inicializarChaveCriptografica(String envKeyBase64, Path keyFilePath) {
        try {
            if (envKeyBase64 != null && !envKeyBase64.isBlank()) {
                byte[] decoded = Base64.getDecoder().decode(envKeyBase64.trim());
                validarTamanhoChave(decoded);
                return decoded;
            }
            if (Files.exists(keyFilePath)) {
                String conteudo = Files.readString(keyFilePath, StandardCharsets.UTF_8).trim();
                byte[] decoded = Base64.getDecoder().decode(conteudo);
                validarTamanhoChave(decoded);
                return decoded;
            }
            if (keyFilePath.getParent() != null) {
                Files.createDirectories(keyFilePath.getParent());
            }
            byte[] novaChave = new byte[32];
            new SecureRandom().nextBytes(novaChave);
            String base64 = Base64.getEncoder().encodeToString(novaChave);
            Files.writeString(keyFilePath, base64, StandardCharsets.UTF_8);
            return novaChave;
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao inicializar chave externa AES-256: " + e.getMessage(), e);
        }
    }

    private void validarTamanhoChave(byte[] chave) {
        if (chave.length != 32) {
            throw new IllegalStateException("A chave AES configurada deve possuir exatamente 256 bits (32 bytes).");
        }
    }

    public Path getDbPath() { return dbPath; }
    public Path getStorageDir() { return storageDir; }
    public byte[] getAesKeyBytes() { return aesKeyBytes.clone(); }
    public long getMaxUploadBytes() { return maxUploadBytes; }
    public int getServerPort() { return serverPort; }
    public boolean isSslEnabled() { return sslEnabled; }
    public int getSslPort() { return sslPort; }
    public String getSslKeystorePath() { return sslKeystorePath; }
    public String getSslKeystorePassword() { return sslKeystorePassword; }
    public ModoDataJud getModoDataJud() { return modoDataJud; }
    public void setModoDataJud(ModoDataJud modoDataJud) { this.modoDataJud = modoDataJud; }
    public String getDataJudBaseUrl() { return dataJudBaseUrl; }
    public String getDataJudTribunalPadrao() { return dataJudTribunalPadrao; }
    public String getDataJudApiKey() { return dataJudApiKey; }
    public int getDataJudTimeoutSeconds() { return dataJudTimeoutSeconds; }
}
