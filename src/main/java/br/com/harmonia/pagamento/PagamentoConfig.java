package br.com.harmonia.pagamento;

import com.mercadopago.MercadoPagoConfig;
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
    ApplicationRunner logCheckoutPro(PagamentoProperties props) {
        return args -> {
            if (props.mercadoPagoConfigurado()) {
                MercadoPagoConfig.setAccessToken(props.getMercadoPago().getAccessToken().strip());
                LOG.info("Checkout Pro do Mercado Pago ativo (sdk-java).");
            } else {
                LOG.warn("Checkout Pro sem access token. Cobranças ficam só no link interno.");
            }
        };
    }
}
