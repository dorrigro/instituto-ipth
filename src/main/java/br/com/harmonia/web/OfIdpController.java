package br.com.harmonia.web;

import br.com.harmonia.openfinance.OfConsentimento;
import br.com.harmonia.service.NegocioException;
import br.com.harmonia.service.OpenFinanceService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Controller
public class OfIdpController {

    private final OpenFinanceService openFinance;

    public OfIdpController(OpenFinanceService openFinance) {
        this.openFinance = openFinance;
    }

    @GetMapping({"/of/as/{banco}/authorize", "/of/idp/{banco}"})
    public void tela(@PathVariable String banco, @RequestParam String state, HttpServletResponse res) throws IOException {
        OfConsentimento pedido = openFinance.pedidoAutorizacao(state);
        if (!pedido.bancoId().equals(banco)) {
            throw new NegocioException("O banco do consentimento não confere.");
        }
        res.sendRedirect(openFinance.irAoBanco(pedido.contaId(), banco));
    }

    @PostMapping({"/of/as/{banco}/authorize", "/of/idp/{banco}/autorizar", "/of/idp/{banco}/recusar"})
    public String recusar(@PathVariable String banco, @RequestParam String state) {
        OfConsentimento pedido = openFinance.pedidoAutorizacao(state);
        if (!pedido.bancoId().equals(banco)) {
            throw new NegocioException("O banco do consentimento não confere.");
        }
        openFinance.marcarRecusado(state);
        return "redirect:/financeiro/open-finance/retorno?error=access_denied&state=" + enc(state);
    }

    private static String enc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }
}
