package br.com.harmonia.web;

import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.TipoLancamento;
import br.com.harmonia.service.AgendaService;
import br.com.harmonia.service.FinanceiroService;
import br.com.harmonia.service.OpenFinanceService;
import br.com.harmonia.service.PacienteService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.harmonia.service.ExtratoArquivos;
import br.com.harmonia.service.ExtratoBancario;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/financeiro")
public class FinanceiroController {

    private final FinanceiroService financeiro;
    private final PacienteService pacientes;
    private final AgendaService agenda;
    private final OpenFinanceService openFinance;

    public FinanceiroController(FinanceiroService financeiro, PacienteService pacientes, AgendaService agenda,
                                OpenFinanceService openFinance) {
        this.financeiro = financeiro;
        this.pacientes = pacientes;
        this.agenda = agenda;
        this.openFinance = openFinance;
    }

    @GetMapping
    public String caixa(@RequestParam(required = false) Long contaId, Model model) {
        agenda.refletirPagamentosNoCaixa();
        model.addAttribute("contaId", contaId);
        model.addAttribute("resumos", financeiro.resumos());
        model.addAttribute("itens", financeiro.todos(contaId));
        model.addAttribute("entraTxt", PainelController.dinheiro(financeiro.totalEntraCentavos(contaId)));
        model.addAttribute("saiTxt", PainelController.dinheiro(financeiro.totalSaiCentavos(contaId)));
        model.addAttribute("saldoTxt", PainelController.dinheiro(financeiro.saldoCentavos(contaId)));
        model.addAttribute("pendenteTxt", PainelController.dinheiro(financeiro.totalPendenteCentavos(contaId)));
        model.addAttribute("pacientes", pacientes.listar(null));
        model.addAttribute("metodos", MetodoPagamento.values());
        model.addAttribute("tipos", TipoLancamento.values());
        model.addAttribute("contasAtivas", financeiro.contasAtivas());
        model.addAttribute("podeNovaConta", financeiro.contas().size() < FinanceiroService.LIMITE_CONTAS);
        model.addAttribute("limiteContas", FinanceiroService.LIMITE_CONTAS);
        model.addAttribute("titulo", "Financeiro");
        model.addAttribute("openFinance", openFinance.ativo());
        model.addAttribute("openFinanceWidget", openFinance.usaWidget());
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        model.addAttribute("extratoDe", hoje.withDayOfMonth(1));
        model.addAttribute("extratoAte", hoje);
        model.addAttribute("contasExtrato", financeiro.contas());
        return "financeiro/caixa";
    }

    @GetMapping(value = "/totais", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Map<String, Object> totais(@RequestParam(required = false) Long contaId) {
        agenda.refletirPagamentosNoCaixa();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("entrada", PainelController.dinheiro(financeiro.totalEntraCentavos(contaId)));
        out.put("retirada", PainelController.dinheiro(financeiro.totalSaiCentavos(contaId)));
        out.put("atual", PainelController.dinheiro(financeiro.saldoCentavos(contaId)));
        out.put("pendente", PainelController.dinheiro(financeiro.totalPendenteCentavos(contaId)));
        List<Map<String, Object>> contas = new ArrayList<>();
        for (FinanceiroService.ResumoConta r : financeiro.resumos()) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("id", r.getConta().getId());
            c.put("entrada", r.getEntraTxt());
            c.put("retirada", r.getSaiTxt());
            c.put("atual", r.getSaldoTxt());
            contas.add(c);
        }
        out.put("contas", contas);
        return out;
    }

    @GetMapping("/extrato")
    public String extrato(@RequestParam Long contaId, @RequestParam LocalDate de, @RequestParam LocalDate ate,
                          Model model) {
        ExtratoBancario e = financeiro.extrato(contaId, de, ate);
        model.addAttribute("titulo", "Extrato bancário");
        model.addAttribute("extrato", e);
        return "financeiro/extrato";
    }

    @GetMapping("/extrato.csv")
    public ResponseEntity<byte[]> extratoCsv(@RequestParam Long contaId, @RequestParam LocalDate de,
                                             @RequestParam LocalDate ate) {
        ExtratoBancario e = financeiro.extrato(contaId, de, ate);
        financeiro.registrarExportacao(contaId, "CSV", de, ate);
        return arquivo(e.getArquivoBase() + ".csv", "text/csv; charset=UTF-8", ExtratoArquivos.csv(e));
    }

    @GetMapping("/extrato.xlsx")
    public ResponseEntity<byte[]> extratoXlsx(@RequestParam Long contaId, @RequestParam LocalDate de,
                                              @RequestParam LocalDate ate) {
        ExtratoBancario e = financeiro.extrato(contaId, de, ate);
        financeiro.registrarExportacao(contaId, "XLSX", de, ate);
        return arquivo(e.getArquivoBase() + ".xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ExtratoArquivos.xlsx(e));
    }

    private static ResponseEntity<byte[]> arquivo(String nome, String tipo, byte[] corpo) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nome + "\"")
                .header(HttpHeaders.CONTENT_TYPE, tipo)
                .body(corpo);
    }

    @PostMapping("/contas")
    public String criarConta(@RequestParam String nome,
                             @RequestParam(required = false) String banco,
                             @RequestParam(required = false) String agencia,
                             @RequestParam(required = false) String numero,
                             @RequestParam(required = false) String pix,
                             RedirectAttributes ra) {
        financeiro.criarConta(nome, banco, agencia, numero, pix);
        ra.addFlashAttribute("ok", "Conta bancária vinculada.");
        return "redirect:/financeiro";
    }

    @PostMapping("/contas/{id}/ativo")
    public String ativo(@PathVariable Long id, @RequestParam boolean ativo, RedirectAttributes ra) {
        financeiro.alterarAtivo(id, ativo);
        ra.addFlashAttribute("ok", ativo ? "Conta ativada." : "Conta desativada.");
        return "redirect:/financeiro";
    }

    @PostMapping("/contas/{id}/excluir")
    public String excluirConta(@PathVariable Long id, RedirectAttributes ra) {
        financeiro.excluirConta(id);
        ra.addFlashAttribute("ok", "Conta bancária excluída.");
        return "redirect:/financeiro";
    }

    @GetMapping(value = "/open-finance/token", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Map<String, String> tokenOpenFinance() {
        return Map.of("accessToken", openFinance.tokenConexao());
    }

    @PostMapping("/contas/{id}/open-finance")
    public String conectarOpenFinance(@PathVariable Long id, @RequestParam(required = false) String itemId,
                                      RedirectAttributes ra) {
        openFinance.conectar(id, itemId);
        ra.addFlashAttribute("ok", "Conta ligada ao Open Finance. Entrada, retirada e valor atual passam a vir do banco.");
        return "redirect:/financeiro";
    }

    @PostMapping("/contas/{id}/open-finance/desconectar")
    public String desconectarOpenFinance(@PathVariable Long id, RedirectAttributes ra) {
        openFinance.desconectar(id);
        ra.addFlashAttribute("ok", "Open Finance desconectado desta conta.");
        return "redirect:/financeiro";
    }

    @PostMapping("/contas/{id}/open-finance/sync")
    public String syncOpenFinance(@PathVariable Long id, RedirectAttributes ra) {
        openFinance.sincronizarAgora(id);
        ra.addFlashAttribute("ok", "Saldos atualizados pelo Open Finance.");
        return "redirect:/financeiro?contaId=" + id;
    }

    @PostMapping
    public String lancar(@RequestParam(required = false) Long pacienteId,
                         @RequestParam Long contaId,
                         @RequestParam String descricao,
                         @RequestParam int reais,
                         @RequestParam int centavos,
                         @RequestParam MetodoPagamento metodo,
                         @RequestParam TipoLancamento tipo,
                         RedirectAttributes ra) {
        financeiro.lancar(pacienteId, contaId, descricao, reais, centavos, metodo, tipo);
        ra.addFlashAttribute("ok", "Movimento registrado e totais atualizados.");
        return "redirect:/financeiro?contaId=" + contaId;
    }

    @PostMapping("/{id}/pagar")
    public String pagar(@PathVariable Long id, @RequestParam(required = false) Long contaId, RedirectAttributes ra) {
        financeiro.baixar(id);
        ra.addFlashAttribute("ok", "Baixa registrada.");
        return voltar(contaId);
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, @RequestParam(required = false) Long contaId, RedirectAttributes ra) {
        financeiro.cancelar(id);
        ra.addFlashAttribute("ok", "Lançamento cancelado.");
        return voltar(contaId);
    }

    private static String voltar(Long contaId) {
        return contaId == null ? "redirect:/financeiro" : "redirect:/financeiro?contaId=" + contaId;
    }
}
