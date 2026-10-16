package br.com.harmonia.pagamento;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PagamentoProperties.class)
public class PagamentoConfig {

    private static final Logger LOG = LoggerFactory.getLogger(PagamentoConfig.class);

    @Bean
    ApplicationRunner prepararSicredi(PagamentoProperties props, SicrediPix sicredi) {
        return args -> {
            if (!sicredi.configurado()) {
                LOG.warn("Pix Sicredi sem credencial ou certificado. Cobranças ficam só no link interno.");
                return;
            }
            LOG.info("Pix Sicredi ativo.");
            String publica = props.getPublicBaseUrl();
            if (publica.startsWith("https://")) {
                sicredi.registrarWebhook(publica + "/api/cobrancas/pix");
            }
        };
    }
}
