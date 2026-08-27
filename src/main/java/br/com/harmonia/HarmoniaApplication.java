package br.com.harmonia;

import br.com.harmonia.security.StartupGuard;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class HarmoniaApplication {

    public static void main(String[] args) {
        StartupGuard.assertSafeEnvironment();
        SpringApplication app = new SpringApplication(HarmoniaApplication.class);
        app.setLogStartupInfo(false);
        app.run(args);
    }
}
