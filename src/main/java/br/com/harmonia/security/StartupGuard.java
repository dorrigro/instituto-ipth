package br.com.harmonia.security;

import org.springframework.core.env.Environment;

public final class StartupGuard {

    private StartupGuard() {
    }

    public static void assertSafeEnvironment() {
        String profiles = System.getProperty("spring.profiles.active",
                System.getenv().getOrDefault("SPRING_PROFILES_ACTIVE", "local"));
        if (profiles.contains("prod")) {
            require("HARMONIA_MASTER_KEY");
            require("HARMONIA_DB_URL");
            require("HARMONIA_DB_USER");
            require("HARMONIA_DB_PASSWORD");
        }
    }

    public static void assertProductionKey(Environment env) {
        if (!isProd(env)) {
            return;
        }
        String key = env.getProperty("harmonia.master-key", "");
        if (key.isBlank() || key.contains("AAAAAAAA")) {
            throw new IllegalStateException("Configuração de produção incompleta.");
        }
    }

    public static boolean isProd(Environment env) {
        for (String p : env.getActiveProfiles()) {
            if ("prod".equals(p)) {
                return true;
            }
        }
        return false;
    }

    private static void require(String name) {
        String v = System.getenv(name);
        if (v == null || v.isBlank()) {
            throw new IllegalStateException("Configuração de produção incompleta.");
        }
    }
}
