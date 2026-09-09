package br.com.harmonia.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final Map<String, Deque<Long>> janelas = new ConcurrentHashMap<>();
    private final int loginMax;
    private final long loginJanela;
    private final int reqMax;
    private final long reqJanela;

    public RateLimitFilter(
            @Value("${harmonia.rate-limit.login-max}") int loginMax,
            @Value("${harmonia.rate-limit.login-window-seconds}") int loginWindow,
            @Value("${harmonia.rate-limit.request-max}") int reqMax,
            @Value("${harmonia.rate-limit.request-window-seconds}") int reqWindow
    ) {
        this.loginMax = loginMax;
        this.loginJanela = loginWindow * 1000L;
        this.reqMax = reqMax;
        this.reqJanela = reqWindow * 1000L;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if ("/financeiro/totais".equals(path) || "/api/cobrancas/notificacao".equals(path)) {
            chain.doFilter(request, response);
            return;
        }
        String ip = LoginHandlers.ip(request);
        long agora = System.currentTimeMillis();
        if (!cabe(ip + "|g", agora, reqMax, reqJanela)) {
            response.sendError(HttpStatus.TOO_MANY_REQUESTS.value());
            return;
        }
        if ("POST".equals(request.getMethod()) && "/entrar".equals(request.getRequestURI())) {
            if (!cabe(ip + "|l", agora, loginMax, loginJanela)) {
                response.sendError(HttpStatus.TOO_MANY_REQUESTS.value());
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean cabe(String chave, long agora, int max, long janela) {
        Deque<Long> q = janelas.computeIfAbsent(chave, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && agora - q.peekFirst() > janela) {
                q.pollFirst();
            }
            if (q.size() >= max) {
                return false;
            }
            q.addLast(agora);
            return true;
        }
    }
}
