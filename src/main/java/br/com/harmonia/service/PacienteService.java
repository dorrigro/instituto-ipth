package br.com.harmonia.service;

import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusPaciente;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.PacienteRepository;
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
    private final CofreClinico cofre;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public PacienteService(PacienteRepository repo, UsuarioRepository usuarios, CofreClinico cofre,
                           SessaoAtual sessao, AuditoriaService auditoria) {
        this.repo = repo;
        this.usuarios = usuarios;
        this.cofre = cofre;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public List<Paciente> listar(String busca) {
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() == Papel.TERAPEUTA) {
            return repo.findByTerapeutaIdOrderByNomeCompletoAsc(eu.getId());
        }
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
        Paciente p = repo.findComTerapeuta(id).orElseThrow(RecursoNaoEncontrado::new);
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() == Papel.TERAPEUTA) {
            if (p.getTerapeuta() == null || !p.getTerapeuta().getId().equals(eu.getId())) {
                throw new AcessoNegado();
            }
        }
        return p;
    }

    @Transactional
    public Paciente salvar(Long id, String nome, String cpf, String telefone, String email,
                           LocalDate nascimento, Long terapeutaId, String obs, StatusPaciente status) {
        if (!sessao.umDe(Papel.ADMIN, Papel.RECEPCAO)) {
            throw new AcessoNegado();
        }
        String dig = CofreClinico.somenteDigitos(cpf);
        if (dig.length() != 11) {
            throw new NegocioException("CPF inválido.");
        }
        Paciente p = id == null ? new Paciente() : visivel(id);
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
        p.setAtualizadoEm(Instant.now());
        if (terapeutaId != null) {
            Usuario t = usuarios.findById(terapeutaId).orElseThrow(RecursoNaoEncontrado::new);
            if (t.getPapel() != Papel.TERAPEUTA) {
                throw new NegocioException("Terapeuta inválido.");
            }
            p.setTerapeuta(t);
        } else {
            p.setTerapeuta(null);
        }
        repo.save(p);
        auditoria.registrar(sessao.obrigatorio(), id == null ? "CRIAR" : "ATUALIZAR", "PACIENTE",
                String.valueOf(p.getId()), sessao.ip(), p.getNomeCompleto());
        return p;
    }

    public String cpf(Paciente p) {
        if (sessao.umDe(Papel.ADMIN, Papel.RECEPCAO, Papel.FINANCEIRO)) {
            return CofreClinico.mascararCpf(cofre.decifrar(p.getCpfCifra()));
        }
        return "***.***.***-**";
    }

    public String telefone(Paciente p) {
        if (sessao.umDe(Papel.ADMIN, Papel.RECEPCAO)) {
            return cofre.decifrar(p.getTelefoneCifra());
        }
        return "—";
    }

    public String email(Paciente p) {
        if (sessao.umDe(Papel.ADMIN, Papel.RECEPCAO, Papel.FINANCEIRO)) {
            return cofre.decifrar(p.getEmailCifra());
        }
        return "—";
    }
}
