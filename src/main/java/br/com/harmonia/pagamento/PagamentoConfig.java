package br.com.harmonia.pagamento;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PagamentoProperties.class)
public class PagamentoConfig {
}
