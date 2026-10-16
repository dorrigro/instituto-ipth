package br.com.harmonia.web;

import br.com.harmonia.domain.Cobranca;
import br.com.harmonia.pagamento.QrPix;
import br.com.harmonia.service.CobrancaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class PagarController {

    private final CobrancaService cobrancas;

    public PagarController(CobrancaService cobrancas) {
        this.cobrancas = cobrancas;
    }

    @GetMapping("/pagar/{token}")
    public String pagar(@PathVariable String token, Model model) {
        cobrancas.sincronizar(token);
        Cobranca c = cobrancas.porToken(token);
        model.addAttribute("cobranca", c);
        model.addAttribute("nomePublico", nomeCurto(c.getPaciente() == null ? null : c.getPaciente().getNomeCompleto()));
        model.addAttribute("pixQr", QrPix.pngDataUri(c.getPixCopiaCola()));
        model.addAttribute("titulo", "Pagamento");
        return "pagar";
    }

    static String nomeCurto(String nome) {
        if (nome == null || nome.isBlank()) {
            return "";
        }
        String[] partes = nome.strip().split("\\s+");
        if (partes.length == 1) {
            return partes[0];
        }
        int cp = partes[partes.length - 1].codePointAt(0);
        return partes[0] + " " + new String(Character.toChars(cp)) + ".";
    }
}
