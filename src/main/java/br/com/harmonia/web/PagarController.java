package br.com.harmonia.web;

import br.com.harmonia.domain.Cobranca;
import br.com.harmonia.service.CobrancaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PagarController {

    private final CobrancaService cobrancas;

    public PagarController(CobrancaService cobrancas) {
        this.cobrancas = cobrancas;
    }

    @GetMapping("/pagar/{token}")
    public String pagar(@PathVariable String token,
                        @RequestParam(required = false) String status,
                        @RequestParam(required = false) String collection_status,
                        @RequestParam(name = "payment_id", required = false) String paymentId,
                        @RequestParam(name = "collection_id", required = false) String collectionId,
                        Model model) {
        String st = status == null || status.isBlank() ? collection_status : status;
        String pid = paymentId == null || paymentId.isBlank() ? collectionId : paymentId;
        cobrancas.retornoPaciente(token, pid);
        Cobranca c = cobrancas.porToken(token);
        model.addAttribute("cobranca", c);
        model.addAttribute("titulo", "Pagamento");
        model.addAttribute("retorno", st);
        return "pagar";
    }
}
