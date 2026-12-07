package br.com.lawhub;

import br.com.lawhub.config.AppConfig;

public class Main {
    public static void main(String[] args) {
        AppConfig config = new AppConfig();
        LawhubApp app = new LawhubApp(config, true);
        app.start(config.getServerPort());

        System.out.println("==============================================================");
        System.out.println(" Lawhub - Software Jurídico (Sprint 4)");
        System.out.println(" Endereço HTTP local: http://localhost:" + app.port());
        if (config.isSslEnabled()) {
            System.out.println(" Endereço HTTPS seguro: https://localhost:" + config.getSslPort());
        } else {
            System.out.println(" Modo Transporte: HTTP local de desenvolvimento (SSL configurável via LAWHUB_SSL_ENABLED)");
        }
        System.out.println(" Banco SQLite: " + config.getDbPath().toAbsolutePath());
        System.out.println(" Modo DataJud: " + config.getModoDataJud().getDescricao());
        System.out.println("==============================================================");

        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
    }
}
