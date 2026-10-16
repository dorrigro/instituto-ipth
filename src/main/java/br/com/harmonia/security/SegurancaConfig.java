package br.com.harmonia.security;

import org.apache.catalina.connector.Connector;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableWebSecurity
public class SegurancaConfig implements WebMvcConfigurer {

    private final LoginHandlers loginHandlers;
    private final RateLimitFilter rateLimitFilter;
    private final BlindagemFilter blindagemFilter;
    private final Environment env;

    public SegurancaConfig(LoginHandlers loginHandlers, RateLimitFilter rateLimitFilter,
                           BlindagemFilter blindagemFilter, Environment env) {
        this.loginHandlers = loginHandlers;
        this.rateLimitFilter = rateLimitFilter;
        this.blindagemFilter = blindagemFilter;
        this.env = env;
        StartupGuard.assertProductionKey(env);
    }

    @Bean
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        CookieCsrfTokenRepository csrfRepo = new CookieCsrfTokenRepository();
        csrfRepo.setCookieName("HARMONIA-CSRF");
        csrfRepo.setCookiePath("/");
        csrfRepo.setCookieCustomizer(cookie -> {
            cookie.httpOnly(true).sameSite("Strict").path("/");
            if (StartupGuard.isProd(env)) {
                cookie.secure(true);
            }
        });
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();

        http
                .csrf(c -> c.csrfTokenRepository(csrfRepo).csrfTokenRequestHandler(csrfHandler)
                        .ignoringRequestMatchers("/api/cobrancas/notificacao"))
                .headers(h -> h
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(f -> f.deny())
                        .xssProtection(x -> x.disable())
                        .httpStrictTransportSecurity(hsts -> {
                            if (StartupGuard.isProd(env)) {
                                hsts.includeSubDomains(true).preload(true).maxAgeInSeconds(31536000);
                            } else {
                                hsts.disable();
                            }
                        })
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .permissionsPolicyHeader(p -> p.policy("camera=(), microphone=(), geolocation=(), payment=(), usb=()"))
                        .contentSecurityPolicy(csp -> {
                            String d = "default-src 'none'; base-uri 'self'; frame-ancestors 'none'; " +
                                    "form-action 'self' https://www.mercadopago.com.br https://www.mercadopago.com; " +
                                    "script-src 'self'; style-src 'self' 'unsafe-inline'; " +
                                    "img-src 'self' data:; font-src 'self'; " +
                                    "connect-src 'self'; " +
                                    "frame-src 'self' https://www.mercadopago.com.br https://www.mercadopago.com; object-src 'none'";
                            if (StartupGuard.isProd(env)) {
                                d += "; upgrade-insecure-requests";
                            }
                            csp.policyDirectives(d);
                        })
                )
                .sessionManagement(s -> s
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(sf -> sf.migrateSession())
                        .maximumSessions(1)
                        .maxSessionsPreventsLogin(false)
                )
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/.env", "/.env.*", "/.git/**", "/actuator/**", "/h2-console/**", "/application.yml").denyAll()
                        .requestMatchers("/entrar", "/css/**", "/js/**", "/img/**", "/favicon.ico", "/erro", "/error", "/robots.txt").permitAll()
                        .requestMatchers("/pagar", "/pagar/**").permitAll()
                        .requestMatchers("/api/cobrancas/notificacao").permitAll()
                        .requestMatchers(HttpMethod.POST, "/entrar").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/financeiro", "/financeiro/**").hasAnyRole("ADMINISTRADOR", "FINANCEIRO")
                        .requestMatchers("/api/cobrancas", "/api/cobrancas/**").hasAnyRole("ADMINISTRADOR", "RECEPCAO", "FINANCEIRO")
                        .requestMatchers("/prontuario/**").hasRole("TERAPEUTA")
                        .requestMatchers("/pacientes/**", "/agenda/**").hasAnyRole("ADMINISTRADOR", "RECEPCAO", "TERAPEUTA")
                        .anyRequest().authenticated()
                )
                .formLogin(f -> f
                        .loginPage("/entrar")
                        .loginProcessingUrl("/entrar")
                        .usernameParameter("username")
                        .passwordParameter("password")
                        .successHandler(loginHandlers)
                        .failureHandler(loginHandlers)
                )
                .logout(l -> l
                        .logoutUrl("/sair")
                        .logoutSuccessUrl("/entrar?saida=1")
                        .invalidateHttpSession(true)
                        .deleteCookies("HARMONIASESS", "HARMONIA-CSRF")
                        .clearAuthentication(true)
                )
                .exceptionHandling(e -> e
                        .accessDeniedPage("/negado")
                )
                .addFilterBefore(blindagemFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> tomcat() {
        return factory -> factory.addConnectorCustomizers((Connector connector) -> {
            connector.setProperty("server", "Harmonia");
            connector.setAllowTrace(false);
            connector.setMaxPostSize(9 * 1024 * 1024);
        });
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.setOrder(Integer.MAX_VALUE);
        registry.addResourceHandler("/css/**").addResourceLocations("classpath:/static/css/").setCachePeriod(86_400);
        registry.addResourceHandler("/js/**").addResourceLocations("classpath:/static/js/").setCachePeriod(86_400);
        registry.addResourceHandler("/img/**").addResourceLocations("classpath:/static/img/").setCachePeriod(86_400);
    }
}
