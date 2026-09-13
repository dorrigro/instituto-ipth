package br.com.harmonia.service;

import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusPaciente;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.repo.CobrancaRepository;
import br.com.harmonia.repo.ConstelacaoRepository;
import br.com.harmonia.repo.LancamentoRepository;
import br.com.harmonia.repo.PacienteRepository;
import br.com.harmonia.repo.ProntuarioRepository;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.CofreClinico;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class PacienteService {

    private final PacienteRepository repo;
    private final UsuarioRepository usuarios;
    private final SessaoRepository sessoes;
    private final ProntuarioRepository prontuarios;
    private final ConstelacaoRepository constelacoes;
    private final LancamentoRepository lancamentos;
    private final CobrancaRepository cobrancas;
    private final CofreClinico cofre;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;
    private final FichaPacienteService fichasPaciente;

    public PacienteService(PacienteRepository repo, UsuarioRepository usuarios, SessaoRepository sessoes,
                           ProntuarioRepository prontuarios, ConstelacaoRepository constelacoes,
                           LancamentoRepository lancamentos, CobrancaRepository cobrancas, CofreClinico cofre,
                           SessaoAtual sessao, AuditoriaService auditoria, FichaPacienteService fichasPaciente) {
        this.repo = repo;
        this.usuarios = usuarios;
        this.sessoes = sessoes;
        this.prontuarios = prontuarios;
        this.constelacoes = constelacoes;
        this.lancamentos = lancamentos;
        this.cobrancas = cobrancas;
        this.cofre = cofre;
        this.sessao = sessao;
        this.auditoria = auditoria;
        this.fichasPaciente = fichasPaciente;
    }

    public List<Paciente> listar(String busca) {
        sessao.obrigatorio();
        if (busca != null && !busca.isBlank()) {
            String q = busca.trim();
            String dig = CofreClinico.somenteDigitos(q);
            if (dig.length() == 11) {
                return repo.findComTerapeutaPorHmac(cofre.hmacCpf(dig)).map(List::of).orElseGet(List::of);
            }
            return repo.buscarPorNome(q);
        }
        return repo.findAllByOrderByNomeCompletoAsc();
    }

    public Paciente visivel(Long id) {
        return repo.findComTerapeuta(id).orElseThrow(RecursoNaoEncontrado::new);
    }

    @Transactional
    public Paciente salvar(Long id, String nome, String cpf, String telefone, String email,
                           LocalDate nascimento, Long terapeutaId, String obs, StatusPaciente status,
                           MetodoPagamento metodoPagamento, String valorSessao) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO)) {
            throw new AcessoNegado();
        }
        Paciente p = id == null ? new Paciente() : visivel(id);
        String dig = CofreClinico.somenteDigitos(cpf);
        boolean mascarado = cpf != null && cpf.indexOf('*') >= 0;
        if (id != null && mascarado) {
            dig = CofreClinico.somenteDigitos(cofre.decifrar(p.getCpfCifra()));
        }
        if (dig.length() != 11) {
            throw new NegocioException("CPF inválido.");
        }
        if (terapeutaId == null) {
            throw new NegocioException("Selecione o terapeuta de referência.");
        }
        if (metodoPagamento == null) {
            throw new NegocioException("Selecione o tipo de pagamento (Pix, cartão ou dinheiro).");
        }
        if (id == null) {
            if (telefone == null || telefone.isBlank()
                    || email == null || email.isBlank()
                    || nascimento == null
                    || obs == null || obs.isBlank()) {
                throw new NegocioException("Preencha todos os campos do novo paciente.");
            }
        }
        if (metodoPagamento != null
                && metodoPagamento != MetodoPagamento.PIX
                && metodoPagamento != MetodoPagamento.CARTAO
                && metodoPagamento != MetodoPagamento.DINHEIRO) {
            throw new NegocioException("Tipo de pagamento inválido.");
        }
        String hmac = cofre.hmacCpf(dig);
        repo.findByCpfHmac(hmac).ifPresent(existente -> {
            if (id == null || !existente.getId().equals(id)) {
                throw new NegocioException("Paciente já cadastrado.");
            }
        });
        p.setNomeCompleto(UsuarioService.limparNome(nome));
        p.setCpfHmac(hmac);
        p.setCpfCifra(cofre.cifrar(dig));
        p.setTelefoneCifra(cofre.cifrar(telefone));
        p.setEmailCifra(cofre.cifrar(email));
        p.setNascimento(nascimento);
        p.setObservacaoRecepcao(obs == null ? null : obs.strip());
        p.setStatus(status == null ? StatusPaciente.ATIVO : status);
        p.setMetodoPagamento(metodoPagamento);
        p.setValorSessaoCentavos(valorSessao == null || valorSessao.isBlank()
                ? 0 : FinanceiroService.parseValorCentavos(valorSessao));
        p.setAtualizadoEm(Instant.now());
        Usuario t = usuarios.findById(terapeutaId).orElseThrow(RecursoNaoEncontrado::new);
        if (t.getPapel() != Papel.TERAPEUTA) {
            throw new NegocioException("Terapeuta inválido.");
        }
        p.setTerapeuta(t);
        repo.save(p);
        auditoria.registrar(sessao.obrigatorio(), id == null ? "CRIAR" : "ATUALIZAR", "PACIENTE",
                String.valueOf(p.getId()), sessao.ip(), p.getNomeCompleto());
        return p;
    }

    @Transactional
    public void excluir(Long id) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO)) {
            throw new AcessoNegado();
        }
        Paciente p = visivel(id);
        cobrancas.deleteByPacienteId(id);
        for (Sessao s : sessoes.findByPacienteIdOrderByInicioDesc(id)) {
            constelacoes.deleteBySessaoId(s.getId());
            prontuarios.deleteBySessaoId(s.getId());
            lancamentos.findBySessaoId(s.getId()).ifPresent(lancamentos::delete);
            sessoes.delete(s);
        }
        lancamentos.deleteAll(lancamentos.findByPacienteId(id));
        constelacoes.deleteByPacienteId(id);
        prontuarios.deleteByPacienteId(id);
        fichasPaciente.excluirDoPaciente(id);
        repo.delete(p);
        auditoria.registrar(sessao.obrigatorio(), "EXCLUIR", "PACIENTE", String.valueOf(id), sessao.ip(), p.getNomeCompleto());
    }

    public String cpf(Paciente p) {
        if (sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO, Papel.FINANCEIRO)) {
            return CofreClinico.mascararCpf(cofre.decifrar(p.getCpfCifra()));
        }
        return "***.***.***-**";
    }

    public String cpfParaFormulario(Paciente p) {
        return cpf(p);
    }

    public String telefone(Paciente p) {
        if (sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO)) {
            return cofre.decifrar(p.getTelefoneCifra());
        }
        return "—";
    }

    public String email(Paciente p) {
        if (sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO, Papel.FINANCEIRO)) {
            return cofre.decifrar(p.getEmailCifra());
        }
        return "—";
    }
}
