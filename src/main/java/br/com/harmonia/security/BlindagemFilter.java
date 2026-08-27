package br.com.harmonia.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BlindagemFilter extends OncePerRequestFilter {

    private static final Set<String> BLOQUEADOS = Set.of(
            ".env", ".git", ".svn", ".ds_store", "application.yml", "application.yaml",
            "application.properties", "pom.xml", "web.xml", "id_rsa", "id_ed25519",
            "docker-compose", "master.key", ".h2.db", "flyway", "actuator", "h2-console",
            "server-status", "phpinfo", ".bak", ".sql", ".jar", "threaddump"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().toLowerCase(Locale.ROOT);
        String qs = request.getQueryString() == null ? "" : request.getQueryString().toLowerCase(Locale.ROOT);
        if (suspeito(path) || suspeito(qs) || path.contains("..") || path.contains("%2e%2e")) {
            response.sendError(HttpStatus.NOT_FOUND.value());
            return;
        }
        String method = request.getMethod();
        if ("TRACE".equals(method) || "TRACK".equals(method) || "OPTIONS".equals(method)) {
            response.sendError(HttpStatus.METHOD_NOT_ALLOWED.value());
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean suspeito(String v) {
        for (String b : BLOQUEADOS) {
            if (v.contains(b)) {
                return true;
            }
        }
        return false;
    }
}
