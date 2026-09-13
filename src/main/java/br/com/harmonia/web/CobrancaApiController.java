package br.com.harmonia.web;

import br.com.harmonia.domain.Cobranca;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.service.CobrancaService;
import br.com.harmonia.service.NegocioException;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/cobrancas")
public class CobrancaApiController {

    private final CobrancaService cobrancas;

    public CobrancaApiController(CobrancaService cobrancas) {
        this.cobrancas = cobrancas;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> criar(HttpServletRequest req) throws IOException {
        String corpo = req.getReader().lines().collect(Collectors.joining());
        Map<String, Object> json = JsonParserFactory.getJsonParser().parseMap(corpo == null || corpo.isBlank() ? "{}" : corpo);
        Long pacienteId = longo(json.get("pacienteId"));
        if (pacienteId == null) {
            throw new NegocioException("Informe o paciente da cobrança.");
        }
        Long sessaoId = longo(json.get("sessaoId"));
        int parcelas = inteiro(json.get("parcelas"), 1);
        String valor = json.get("valor") != null ? String.valueOf(json.get("valor")) : null;
        if ((valor == null || valor.isBlank()) && json.get("valorCentavos") != null) {
            int cents = inteiro(json.get("valorCentavos"), 0);
            valor = (cents / 100) + "," + String.format("%02d", Math.abs(cents % 100));
        }
        String descricao = json.get("descricao") == null ? null : String.valueOf(json.get("descricao"));
        MetodoPagamento metodo = metodoPagamento(json.get("metodo"));
        Cobranca c = cobrancas.gerar(pacienteId, sessaoId, valor, parcelas, descricao, metodo);
        return cobrancas.resposta(c);
    }

    @GetMapping(value = "/{id:\\d+}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> ver(@PathVariable Long id) {
        return cobrancas.resposta(cobrancas.visivel(id));
    }

    @PostMapping(value = "/{id:\\d+}/confirmar", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> confirmar(@PathVariable Long id) {
        cobrancas.confirmar(id);
        return cobrancas.resposta(cobrancas.visivel(id));
    }

    @PostMapping(value = "/{id:\\d+}/cancelar", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> cancelar(@PathVariable Long id) {
        cobrancas.cancelar(id);
        return cobrancas.resposta(cobrancas.visivel(id));
    }

    @RequestMapping(value = "/notificacao", method = {RequestMethod.GET, RequestMethod.POST})
    public Map<String, String> notificacao(@RequestParam(required = false) String topic,
                                           @RequestParam(required = false) String id,
                                           HttpServletRequest req) throws IOException {
        String corpo = "POST".equalsIgnoreCase(req.getMethod())
                ? req.getReader().lines().collect(Collectors.joining())
                : "";
        cobrancas.notificacao(topic, id, corpo);
        return Map.of("ok", "1");
    }

    private static Long longo(Object v) {
        if (v == null) {
            return null;
        }
        String t = String.valueOf(v).strip();
        if (t.isEmpty() || "null".equals(t)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int inteiro(Object v, int padrao) {
        if (v == null) {
            return padrao;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).strip());
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    private static MetodoPagamento metodoPagamento(Object v) {
        if (v == null) {
            return MetodoPagamento.PIX;
        }
        try {
            return MetodoPagamento.valueOf(String.valueOf(v).strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            return MetodoPagamento.PIX;
        }
    }
}
