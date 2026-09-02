package br.com.harmonia.service;

import br.com.harmonia.domain.Constelacao;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Prontuario;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusSessao;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.ConstelacaoRepository;
import br.com.harmonia.repo.ProntuarioRepository;
import br.com.harmonia.security.CofreClinico;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class ProntuarioService {

    private final ProntuarioRepository repo;
    private final ConstelacaoRepository constelacoes;
    private final AgendaService agenda;
    private final CofreClinico cofre;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public ProntuarioService(ProntuarioRepository repo, ConstelacaoRepository constelacoes, AgendaService agenda,
                             CofreClinico cofre, SessaoAtual sessao, AuditoriaService auditoria) {
        this.repo = repo;
        this.constelacoes = constelacoes;
        this.agenda = agenda;
        this.cofre = cofre;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public String abrir(Long sessaoId) {
        terapeuta();
        agenda.visivel(sessaoId);
        return repo.findBySessaoId(sessaoId)
                .map(p -> cofre.decifrar(p.getNotaCifra()))
                .orElse("");
    }

    public String abrirConstelacao(Long sessaoId) {
        terapeuta();
        agenda.visivel(sessaoId);
        return constelacoes.findBySessaoId(sessaoId)
                .map(c -> cofre.decifrar(c.getObservacaoCifra()))
                .orElse("");
    }

    public LocalDate dataConstelacao(Long sessaoId) {
        terapeuta();
        Sessao s = agenda.visivel(sessaoId);
        return constelacoes.findBySessaoId(sessaoId)
                .map(Constelacao::getDataEvento)
                .orElseGet(() -> LocalDate.ofInstant(s.getInicio(), ZoneId.of("America/Sao_Paulo")));
    }

    public boolean temFicha(Long sessaoId) {
        return repo.findBySessaoId(sessaoId).isPresent();
    }

    public Instant atualizadoDaSessao(Long sessaoId) {
        return repo.findBySessaoId(sessaoId).map(Prontuario::getAtualizadoEm).orElse(null);
    }

    public String textoSessao(Long sessaoId) {
        return repo.findBySessaoId(sessaoId)
                .map(p -> cofre.decifrar(p.getNotaCifra()))
                .orElse("");
    }

    public String textoConstelacao(Constelacao c) {
        if (c == null || c.getObservacaoCifra() == null) {
            return "";
        }
        return cofre.decifrar(c.getObservacaoCifra());
    }

    public boolean temConstelacao(Long sessaoId) {
        return constelacoes.findBySessaoId(sessaoId).isPresent();
    }

    public List<Constelacao> doPaciente(Long pacienteId) {
        sessao.obrigatorio();
        return constelacoes.findByPacienteIdComTerapeuta(pacienteId);
    }

    @Transactional
    public void gravar(Long sessaoId, String texto) {
        Usuario eu = terapeuta();
        if (texto == null || texto.strip().length() < 8) {
            throw new NegocioException("A observação da sessão precisa ter conteúdo mínimo.");
        }
        if (texto.length() > 4000) {
            throw new NegocioException("Observação muito longa.");
        }
        Sessao s = agenda.visivel(sessaoId);
        Prontuario p = repo.findBySessaoId(sessaoId).orElseGet(Prontuario::new);
        p.setSessao(s);
        p.setPaciente(s.getPaciente());
        p.setTerapeuta(eu);
        p.setNotaCifra(cofre.cifrar(texto.strip()));
        p.setAtualizadoEm(Instant.now());
        repo.save(p);
        if (s.getStatus() == StatusSessao.PRESENTE || s.getStatus() == StatusSessao.AGENDADA
                || s.getStatus() == StatusSessao.CONFIRMADA || s.getStatus() == StatusSessao.AGUARDANDO) {
            s.setStatus(StatusSessao.CONCLUIDA);
        }
        auditoria.registrar(eu, "FICHA_SESSAO", "SESSAO", String.valueOf(sessaoId), sessao.ip(), "observacao protegida");
    }

    @Transactional
    public void gravarConstelacao(Long sessaoId, LocalDate dataEvento, String texto) {
        Usuario eu = terapeuta();
        if (texto == null || texto.strip().length() < 8) {
            throw new NegocioException("A ficha de constelação precisa ter conteúdo mínimo.");
        }
        if (texto.length() > 4000) {
            throw new NegocioException("Observação muito longa.");
        }
        Sessao s = agenda.visivel(sessaoId);
        Constelacao c = constelacoes.findBySessaoId(sessaoId).orElseGet(Constelacao::new);
        c.setSessao(s);
        c.setPaciente(s.getPaciente());
        c.setTerapeuta(eu);
        c.setDataEvento(dataEvento == null ? LocalDate.ofInstant(s.getInicio(), ZoneId.of("America/Sao_Paulo")) : dataEvento);
        c.setObservacaoCifra(cofre.cifrar(texto.strip()));
        c.setAtualizadoEm(Instant.now());
        constelacoes.save(c);
        auditoria.registrar(eu, "FICHA_CONSTELACAO", "SESSAO", String.valueOf(sessaoId), sessao.ip(), "observacao protegida");
    }

    private Usuario terapeuta() {
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() != Papel.TERAPEUTA) {
            throw new AcessoNegado();
        }
        return eu;
    }
}
