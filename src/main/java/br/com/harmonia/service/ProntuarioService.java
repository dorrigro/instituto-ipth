package br.com.harmonia.service;

import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Prontuario;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusSessao;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.ProntuarioRepository;
import br.com.harmonia.security.CofreClinico;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class ProntuarioService {

    private final ProntuarioRepository repo;
    private final AgendaService agenda;
    private final CofreClinico cofre;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public ProntuarioService(ProntuarioRepository repo, AgendaService agenda, CofreClinico cofre,
                             SessaoAtual sessao, AuditoriaService auditoria) {
        this.repo = repo;
        this.agenda = agenda;
        this.cofre = cofre;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public String abrir(Long sessaoId) {
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() != Papel.TERAPEUTA) {
            throw new AcessoNegado();
        }
        Sessao s = agenda.visivel(sessaoId);
        return repo.findBySessaoId(sessaoId)
                .map(p -> cofre.decifrar(p.getNotaCifra()))
                .orElse("");
    }

    @Transactional
    public void gravar(Long sessaoId, String texto) {
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() != Papel.TERAPEUTA) {
            throw new AcessoNegado();
        }
        if (texto == null || texto.strip().length() < 8) {
            throw new NegocioException("A nota clínica precisa ter conteúdo mínimo.");
        }
        if (texto.length() > 4000) {
            throw new NegocioException("Nota muito longa.");
        }
        Sessao s = agenda.visivel(sessaoId);
        Prontuario p = repo.findBySessaoId(sessaoId).orElseGet(Prontuario::new);
        p.setSessao(s);
        p.setPaciente(s.getPaciente());
        p.setTerapeuta(eu);
        p.setNotaCifra(cofre.cifrar(texto.strip()));
        p.setAtualizadoEm(Instant.now());
        repo.save(p);
        if (s.getStatus() == StatusSessao.PRESENTE || s.getStatus() == StatusSessao.AGENDADA || s.getStatus() == StatusSessao.CONFIRMADA) {
            s.setStatus(StatusSessao.CONCLUIDA);
        }
        auditoria.registrar(eu, "PRONTUARIO", "SESSAO", String.valueOf(sessaoId), sessao.ip(), "nota protegida");
    }
}
