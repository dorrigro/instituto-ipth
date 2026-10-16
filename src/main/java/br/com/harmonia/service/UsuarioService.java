package br.com.harmonia.service;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.harmonia.domain.Cobranca;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.TemaVisual;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.CobrancaRepository;
import br.com.harmonia.repo.ConstelacaoRepository;
import br.com.harmonia.repo.FichaAnexoRepository;
import br.com.harmonia.repo.FichaNotaRepository;
import br.com.harmonia.repo.FichaRegistroRepository;
import br.com.harmonia.repo.LancamentoRepository;
import br.com.harmonia.repo.PacienteRepository;
import br.com.harmonia.repo.ProntuarioRepository;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.SessaoAtual;
import jakarta.persistence.EntityManager;

@Service
public class UsuarioService {

    private static final Pattern LOGIN = Pattern.compile("^[a-z0-9._-]{3,64}$");
    private static final Pattern SENHA = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,80}$");

    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;
    private final AuditoriaService auditoria;
    private final SessaoAtual sessao;
    private final PacienteRepository pacientes;
    private final SessaoRepository sessoes;
    private final ProntuarioRepository prontuarios;
    private final ConstelacaoRepository constelacoes;
    private final LancamentoRepository lancamentos;
    private final CobrancaRepository cobrancas;
    private final FichaAnexoRepository anexos;
    private final FichaNotaRepository notas;
    private final FichaRegistroRepository registros;
    private final EntityManager em;

    public UsuarioService(UsuarioRepository repo, PasswordEncoder encoder, AuditoriaService auditoria,
                          SessaoAtual sessao, PacienteRepository pacientes, SessaoRepository sessoes,
                          ProntuarioRepository prontuarios, ConstelacaoRepository constelacoes,
                          LancamentoRepository lancamentos, CobrancaRepository cobrancas,
                          FichaAnexoRepository anexos, FichaNotaRepository notas,
                          FichaRegistroRepository registros, EntityManager em) {
        this.repo = repo;
        this.encoder = encoder;
        this.auditoria = auditoria;
        this.sessao = sessao;
        this.pacientes = pacientes;
        this.sessoes = sessoes;
        this.prontuarios = prontuarios;
        this.constelacoes = constelacoes;
        this.lancamentos = lancamentos;
        this.cobrancas = cobrancas;
        this.anexos = anexos;
        this.notas = notas;
        this.registros = registros;
        this.em = em;
    }

    public List<Usuario> todos() {
        return repo.findAllByOrderByNomeCompletoAsc();
    }

    public List<Usuario> terapeutas() {
        return repo.findByPapelAndAtivoTrueOrderByNomeCompletoAsc(Papel.TERAPEUTA);
    }

    public Usuario porId(Long id) {
        return repo.findById(id).orElseThrow(() -> new RecursoNaoEncontrado());
    }

    @Transactional
    public void criar(String login, String senha, String confirmacao, String nome, String email, Papel papel) {
        if (sessao.obrigatorio().getPapel() != Papel.ADMINISTRADOR) {
            throw new AcessoNegado();
        }
        login = login == null ? "" : login.trim().toLowerCase();
        if (!LOGIN.matcher(login).matches()) {
            throw new NegocioException("Login inválido.");
        }
        if (repo.existsByLogin(login)) {
            throw new NegocioException("Login indisponível.");
        }
        exigirSenhasIguais(senha, confirmacao);
        validarSenha(senha);
        Usuario u = new Usuario();
        u.setLogin(login);
        u.setSenhaHash(encoder.encode(senha));
        u.setNomeCompleto(limparNome(nome));
        u.setEmail(limparEmail(email));
        u.setPapel(papel);
        u.setAtivo(true);
        padraoNotificacoes(u, papel);
        repo.save(u);
        auditoria.registrar(sessao.obrigatorio(), "CRIAR", "USUARIO", u.getLogin(), sessao.ip(), papel.name());
    }

    @Transactional
    public void atualizar(Long id, String nome, String email, Papel papel, boolean ativo, String novaSenha) {
        if (sessao.obrigatorio().getPapel() != Papel.ADMINISTRADOR) {
            throw new AcessoNegado();
        }
        Usuario u = porId(id);
        u.setNomeCompleto(limparNome(nome));
        u.setEmail(limparEmail(email));
        u.setPapel(papel);
        u.setAtivo(ativo);
        if (novaSenha != null && !novaSenha.isBlank()) {
            validarSenha(novaSenha);
            u.setSenhaHash(encoder.encode(novaSenha));
        }
        repo.save(u);
        auditoria.registrar(sessao.obrigatorio(), "ATUALIZAR", "USUARIO", u.getLogin(), sessao.ip(), papel.name());
    }

    @Transactional
    public void atualizarPapel(Long id, Papel papel) {
        if (sessao.obrigatorio().getPapel() != Papel.ADMINISTRADOR) {
            throw new AcessoNegado();
        }
        if (papel == null) {
            throw new NegocioException("Tipo de conta inválido.");
        }
        Usuario u = porId(id);
        if (u.getPapel() == Papel.ADMINISTRADOR && papel != Papel.ADMINISTRADOR
                && repo.countByPapelAndAtivoTrueAndIdNot(Papel.ADMINISTRADOR, u.getId()) == 0) {
            throw new NegocioException("É preciso manter ao menos um administrador.");
        }
        u.setPapel(papel);
        padraoNotificacoes(u, papel);
        repo.save(u);
        auditoria.registrar(sessao.obrigatorio(), "CONTA_TIPO", "USUARIO", u.getLogin(), sessao.ip(), papel.name());
    }

    @Transactional
    public void redefinirSenha(Long id, String senhaAtual, String novaSenha, String confirmacao) {
        if (sessao.obrigatorio().getPapel() != Papel.ADMINISTRADOR) {
            throw new AcessoNegado();
        }
        Usuario admin = sessao.obrigatorio();
        if (senhaAtual == null || !encoder.matches(senhaAtual, admin.getSenhaHash())) {
            throw new NegocioException("Senha atual incorreta.");
        }
        exigirSenhasIguais(novaSenha, confirmacao);
        validarSenha(novaSenha);
        Usuario u = porId(id);
        if (encoder.matches(novaSenha, u.getSenhaHash())) {
            throw new NegocioException("A nova senha precisa ser diferente da atual.");
        }
        u.setSenhaHash(encoder.encode(novaSenha));
        u.setFalhasLogin(0);
        u.setBloqueadoAte(null);
        repo.save(u);
        auditoria.registrar(admin, "REDEFINIR_SENHA", "USUARIO", u.getLogin(), sessao.ip(), "senha");
    }

    @Transactional
    public void excluir(Long id) {
        if (sessao.obrigatorio().getPapel() != Papel.ADMINISTRADOR) {
            throw new AcessoNegado();
        }
        Usuario u = porId(id);
        if (u.getId().equals(sessao.obrigatorio().getId())) {
            throw new NegocioException("Você não pode excluir o próprio acesso.");
        }
        if (u.getPapel() == Papel.ADMINISTRADOR && repo.countByPapelAndAtivoTrueAndIdNot(Papel.ADMINISTRADOR, u.getId()) == 0) {
            throw new NegocioException("Mantenha pelo menos um administrador.");
        }
        for (var p : pacientes.findByTerapeutaIdOrderByNomeCompletoAsc(id)) {
            p.setTerapeuta(null);
            pacientes.save(p);
        }
        Usuario substituto = sessao.obrigatorio();
        for (Cobranca c : cobrancas.findByCriadoPorId(id)) {
            c.setCriadoPor(substituto);
            cobrancas.save(c);
        }
        for (var a : anexos.findByCriadoPorId(id)) {
            a.setCriadoPor(substituto);
            anexos.save(a);
        }
        for (var n : notas.findByAtualizadoPorId(id)) {
            n.setAtualizadoPor(substituto);
            notas.save(n);
        }
        for (var r : registros.findByTerapeutaId(id)) {
            r.setTerapeuta(substituto);
            registros.save(r);
        }
        for (Sessao s : sessoes.findByTerapeutaId(id)) {
            for (Cobranca c : cobrancas.findBySessaoId(s.getId())) {
                c.setSessao(null);
                cobrancas.save(c);
            }
            em.flush();
            constelacoes.deleteBySessaoId(s.getId());
            prontuarios.deleteBySessaoId(s.getId());
            lancamentos.findBySessaoId(s.getId()).ifPresent(lancamentos::delete);
            sessoes.delete(s);
        }
        for (Sessao s : sessoes.findByCriadoPorId(id)) {
            s.setCriadoPor(substituto);
            sessoes.save(s);
        }
        for (var l : lancamentos.findByCriadoPorId(id)) {
            l.setCriadoPor(substituto);
            lancamentos.save(l);
        }
        constelacoes.deleteByTerapeutaId(id);
        prontuarios.deleteByTerapeutaId(id);
        em.flush();
        repo.delete(u);
        auditoria.registrar(substituto, "EXCLUIR", "USUARIO", u.getLogin(), sessao.ip(), u.getPapel().name());
    }

    @Transactional
    public void atualizarPerfil(String nome, String email, String telefone) {
        Usuario u = sessao.obrigatorio();
        if (u.getPapel() == Papel.ADMINISTRADOR) {
            u.setNomeCompleto(limparNome(nome));
        }
        String e = limparEmail(email);
        if (e != null && repo.existsByEmailIgnoreCaseAndIdNot(e, u.getId())) {
            throw new NegocioException("E-mail já utilizado por outra conta.");
        }
        u.setEmail(e);
        u.setTelefone(limparOpcional(telefone, 40));
        repo.save(u);
        auditoria.registrar(u, "CONTA_PERFIL", "USUARIO", u.getLogin(), sessao.ip(), "perfil");
    }

    @Transactional
    public void atualizarTema(TemaVisual tema) {
        Usuario u = sessao.obrigatorio();
        u.setTema(tema == null ? TemaVisual.AZUL : tema);
        repo.save(u);
        auditoria.registrar(u, "CONTA_TEMA", "USUARIO", u.getLogin(), sessao.ip(), u.getTema().name());
    }

    @Transactional
    public void atualizarNotificacoes(boolean ativas, boolean terapia, boolean financeiro, boolean recepcao) {
        Usuario u = sessao.obrigatorio();
        u.setNotificacoesAtivas(ativas);
        u.setNotifTerapia(terapia);
        u.setNotifFinanceiro(u.getPapel() == Papel.TERAPEUTA ? false : financeiro);
        u.setNotifRecepcao(recepcao);
        repo.save(u);
        auditoria.registrar(u, "CONTA_NOTIF", "USUARIO", u.getLogin(), sessao.ip(), ativas ? "on" : "off");
    }

    @Transactional
    public void alterarSenha(String atual, String nova, String confirmacao) {
        Usuario u = sessao.obrigatorio();
        if (atual == null || !encoder.matches(atual, u.getSenhaHash())) {
            throw new NegocioException("Senha atual incorreta.");
        }
        exigirSenhasIguais(nova, confirmacao);
        if (encoder.matches(nova, u.getSenhaHash())) {
            throw new NegocioException("A nova senha precisa ser diferente da atual.");
        }
        validarSenha(nova);
        u.setSenhaHash(encoder.encode(nova));
        u.setFalhasLogin(0);
        u.setBloqueadoAte(null);
        repo.save(u);
        auditoria.registrar(u, "CONTA_SENHA", "USUARIO", u.getLogin(), sessao.ip(), "senha");
    }

    static void padraoNotificacoes(Usuario u, Papel papel) {
        u.setNotificacoesAtivas(true);
        u.setNotifTerapia(papel == Papel.TERAPEUTA || papel == Papel.ADMINISTRADOR);
        u.setNotifFinanceiro(papel == Papel.FINANCEIRO || papel == Papel.ADMINISTRADOR);
        u.setNotifRecepcao(papel == Papel.RECEPCAO || papel == Papel.ADMINISTRADOR);
    }

    static String limparOpcional(String v, int max) {
        if (v == null || v.isBlank()) {
            return null;
        }
        String s = v.strip().replaceAll("\\s+", " ");
        if (s.length() > max) {
            throw new NegocioException("Campo excede o tamanho permitido.");
        }
        return s;
    }

    static void exigirSenhasIguais(String senha, String confirmacao) {
        if (senha == null || !senha.equals(confirmacao)) {
            throw new NegocioException("A confirmação deve ser idêntica à nova senha.");
        }
    }

    public static void validarSenha(String senha) {
        if (senha == null || !SENHA.matcher(senha).matches()) {
            throw new NegocioException("Senha fraca. Use 8+ caracteres com maiúscula, minúscula, número e símbolo.");
        }
    }

    static String limparNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new NegocioException("Nome obrigatório.");
        }
        String n = nome.strip().replaceAll("\\s+", " ");
        if (n.length() < 3 || n.length() > 160) {
            throw new NegocioException("Nome inválido.");
        }
        return n;
    }

    static String limparEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String e = email.trim().toLowerCase();
        if (!e.contains("@") || e.length() > 180) {
            throw new NegocioException("E-mail inválido.");
        }
        return e;
    }
}
