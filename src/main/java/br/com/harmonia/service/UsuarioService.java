package br.com.harmonia.service;

import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class UsuarioService {

    private static final Pattern LOGIN = Pattern.compile("^[a-z0-9._-]{3,64}$");
    private static final Pattern SENHA = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,80}$");

    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;
    private final AuditoriaService auditoria;
    private final SessaoAtual sessao;

    public UsuarioService(UsuarioRepository repo, PasswordEncoder encoder, AuditoriaService auditoria, SessaoAtual sessao) {
        this.repo = repo;
        this.encoder = encoder;
        this.auditoria = auditoria;
        this.sessao = sessao;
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
    public void criar(String login, String senha, String nome, String email, Papel papel) {
        login = login == null ? "" : login.trim().toLowerCase();
        if (!LOGIN.matcher(login).matches()) {
            throw new NegocioException("Login inválido.");
        }
        if (repo.existsByLogin(login)) {
            throw new NegocioException("Login indisponível.");
        }
        validarSenha(senha);
        Usuario u = new Usuario();
        u.setLogin(login);
        u.setSenhaHash(encoder.encode(senha));
        u.setNomeCompleto(limparNome(nome));
        u.setEmail(limparEmail(email));
        u.setPapel(papel);
        u.setAtivo(true);
        repo.save(u);
        auditoria.registrar(sessao.obrigatorio(), "CRIAR", "USUARIO", u.getLogin(), sessao.ip(), papel.name());
    }

    @Transactional
    public void atualizar(Long id, String nome, String email, Papel papel, boolean ativo, String novaSenha) {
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

    public static void validarSenha(String senha) {
        if (senha == null || !SENHA.matcher(senha).matches()) {
            throw new NegocioException("Senha fraca. Use 12+ caracteres com maiúscula, minúscula, número e símbolo.");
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
