package br.com.harmonia.web;

import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.service.FinanceiroService;
import br.com.harmonia.service.PacienteService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/financeiro")
public class FinanceiroController {

    private final FinanceiroService financeiro;
    private final PacienteService pacientes;

    public FinanceiroController(FinanceiroService financeiro, PacienteService pacientes) {
        this.financeiro = financeiro;
        this.pacientes = pacientes;
    }

    @GetMapping
    public String caixa(Model model) {
        model.addAttribute("itens", financeiro.todos());
        model.addAttribute("pagoTxt", PainelController.dinheiro(financeiro.totalPagoCentavos()));
        model.addAttribute("pendenteTxt", PainelController.dinheiro(financeiro.totalPendenteCentavos()));
        model.addAttribute("pacientes", pacientes.listar(null));
        model.addAttribute("metodos", MetodoPagamento.values());
        model.addAttribute("titulo", "Financeiro");
        return "financeiro/caixa";
    }

    @PostMapping
    public String lancar(@RequestParam Long pacienteId,
                         @RequestParam String descricao,
                         @RequestParam int reais,
                         @RequestParam int centavos,
                         @RequestParam MetodoPagamento metodo,
                         RedirectAttributes ra) {
        financeiro.lancar(pacienteId, descricao, reais, centavos, metodo);
        ra.addFlashAttribute("ok", "Lançamento criado.");
        return "redirect:/financeiro";
    }

    @PostMapping("/{id}/pagar")
    public String pagar(@PathVariable Long id, RedirectAttributes ra) {
        financeiro.baixar(id);
        ra.addFlashAttribute("ok", "Baixa registrada.");
        return "redirect:/financeiro";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, RedirectAttributes ra) {
        financeiro.cancelar(id);
        ra.addFlashAttribute("ok", "Lançamento cancelado.");
        return "redirect:/financeiro";
    }
}
