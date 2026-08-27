package br.com.harmonia.service;

import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusSessao;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class AgendaService {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final List<StatusSessao> CANCELADOS = List.of(StatusSessao.CANCELADA);

    private final SessaoRepository repo;
    private final PacienteService pacientes;
    private final UsuarioRepository usuarios;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public AgendaService(SessaoRepository repo, PacienteService pacientes, UsuarioRepository usuarios,
                         SessaoAtual sessao, AuditoriaService auditoria) {
        this.repo = repo;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public List<Sessao> doDia(LocalDate dia) {
        Instant de = dia.atStartOfDay(ZONE).toInstant();
        Instant ate = dia.plusDays(1).atStartOfDay(ZONE).toInstant();
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() == Papel.TERAPEUTA) {
            return repo.findByTerapeutaIdAndInicioBetweenOrderByInicioAsc(eu.getId(), de, ate);
        }
        return repo.findByInicioBetweenOrderByInicioAsc(de, ate);
    }

    public Sessao visivel(Long id) {
        Sessao s = repo.findComRelacoes(id).orElseThrow(RecursoNaoEncontrado::new);
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() == Papel.TERAPEUTA && !s.getTerapeuta().getId().equals(eu.getId())) {
            throw new AcessoNegado();
        }
        return s;
    }

    @Transactional
    public Sessao agendar(Long pacienteId, Long terapeutaId, Instant inicio, Instant fim, String tipo) {
        if (!sessao.umDe(Papel.ADMIN, Papel.RECEPCAO)) {
            throw new AcessoNegado();
        }
        if (fim == null || inicio == null || !fim.isAfter(inicio)) {
            throw new NegocioException("Horário inválido.");
        }
        Paciente p = pacientes.visivel(pacienteId);
        Usuario t = usuarios.findById(terapeutaId).orElseThrow(RecursoNaoEncontrado::new);
        if (t.getPapel() != Papel.TERAPEUTA || !t.isAtivo()) {
            throw new NegocioException("Terapeuta inválido.");
        }
        if (repo.conflitos(t.getId(), inicio, fim, null, CANCELADOS) > 0) {
            throw new NegocioException("Horário já ocupado para este terapeuta.");
        }
        Sessao s = new Sessao();
        s.setPaciente(p);
        s.setTerapeuta(t);
        s.setInicio(inicio);
        s.setFim(fim);
        s.setTipo(tipo == null || tipo.isBlank() ? "INDIVIDUAL" : tipo.strip());
        s.setStatus(StatusSessao.AGENDADA);
        s.setCriadoPor(sessao.obrigatorio());
        repo.save(s);
        auditoria.registrar(sessao.obrigatorio(), "AGENDAR", "SESSAO", String.valueOf(s.getId()), sessao.ip(), p.getNomeCompleto());
        return s;
    }

    @Transactional
    public void status(Long id, StatusSessao status) {
        Sessao s = visivel(id);
        Usuario eu = sessao.obrigatorio();
        if (status == StatusSessao.PRESENTE && !sessao.umDe(Papel.ADMIN, Papel.RECEPCAO)) {
            throw new AcessoNegado();
        }
        if (status == StatusSessao.CONCLUIDA && eu.getPapel() != Papel.TERAPEUTA && eu.getPapel() != Papel.ADMIN) {
            throw new AcessoNegado();
        }
        s.setStatus(status);
        repo.save(s);
        auditoria.registrar(eu, "STATUS", "SESSAO", String.valueOf(s.getId()), sessao.ip(), status.name());
    }
}
