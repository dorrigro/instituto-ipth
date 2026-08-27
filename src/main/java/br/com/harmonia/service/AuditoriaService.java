package br.com.harmonia.service;

import br.com.harmonia.domain.Auditoria;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.AuditoriaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditoriaService {

    private final AuditoriaRepository repo;

    public AuditoriaService(AuditoriaRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public void registrar(Usuario ator, String acao, String entidade, String entidadeId, String ip, String detalhe) {
        Auditoria a = new Auditoria();
        if (ator != null) {
            a.setAtorId(ator.getId());
            a.setAtorLogin(ator.getLogin());
        }
        a.setAcao(acao);
        a.setEntidade(entidade);
        a.setEntidadeId(sanitizar(entidadeId, 64));
        a.setIp(sanitizar(ip, 64));
        a.setDetalhe(sanitizar(detalhe, 400));
        repo.save(a);
    }

    public List<Auditoria> recentes() {
        return repo.findTop200ByOrderByCriadoEmDesc();
    }

    private static String sanitizar(String v, int max) {
        if (v == null) {
            return null;
        }
        String s = v.replaceAll("[\\r\\n\\t]", " ").strip();
        return s.length() > max ? s.substring(0, max) : s;
    }
}
