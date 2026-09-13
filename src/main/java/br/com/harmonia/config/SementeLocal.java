package br.com.harmonia.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.harmonia.domain.Clinica;
import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusPaciente;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.ClinicaRepository;
import br.com.harmonia.repo.PacienteRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.CofreClinico;

@Component
@ConditionalOnProperty(name = "harmonia.seed", havingValue = "true")
public class SementeLocal implements ApplicationRunner {

    private final UsuarioRepository usuarios;
    private final PacienteRepository pacientes;
    private final ClinicaRepository clinica;
    private final PasswordEncoder encoder;
    private final CofreClinico cofre;

    public SementeLocal(UsuarioRepository usuarios, PacienteRepository pacientes, ClinicaRepository clinica,
                        PasswordEncoder encoder, CofreClinico cofre) {
        this.usuarios = usuarios;
        this.pacientes = pacientes;
        this.clinica = clinica;
        this.encoder = encoder;
        this.cofre = cofre;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean primeiraInstalacao = usuarios.count() == 0;
        if (primeiraInstalacao) {
            criar("admin", "Harmonia#Admin2026!", "Helena Vasconcelos", Papel.ADMINISTRADOR);
            criar("financeiro", "Harmonia#Finan2026!", "Marcos Pires", Papel.FINANCEIRO);
            criar("recepcao", "Harmonia#Recep2026!", "Lívia Andrade", Papel.RECEPCAO);
            Usuario tera = criar("terapeuta", "Harmonia#Tera2026!", "Dra. Clara Menezes", Papel.TERAPEUTA);
            paciente("Ana Beatriz Lopes", "39053344705", "11987654321", tera);
            paciente("João Pedro Nunes", "15350946056", "11999998888", tera);
        } else if (usuarios.countByPapel(Papel.ADMINISTRADOR) == 0) {
            criar("admin", "Harmonia#Admin2026!", "Helena Vasconcelos", Papel.ADMINISTRADOR);
        }
        Clinica c = clinica.findById(1L).orElseGet(Clinica::new);
        c.setNome("Instituto Centro Terapêutico IPTH");
        if (c.getCidade() == null) {
            c.setCidade("São Paulo");
            c.setFone("(11) 3000-2000");
            c.setSobre("Cuidado clínico com ética, sigilo e presença.");
        }
        clinica.save(c);
    }

    private Usuario criar(String login, String senha, String nome, Papel papel) {
        return usuarios.findByLogin(login).orElseGet(() -> {
            Usuario u = new Usuario();
            u.setLogin(login);
            u.setSenhaHash(encoder.encode(senha));
            u.setNomeCompleto(nome);
            u.setPapel(papel);
            u.setAtivo(true);
            return usuarios.save(u);
        });
    }

    private void paciente(String nome, String cpf, String fone, Usuario tera) {
        Paciente p = new Paciente();
        p.setNomeCompleto(nome);
        p.setCpfHmac(cofre.hmacCpf(cpf));
        p.setCpfCifra(cofre.cifrar(cpf));
        p.setTelefoneCifra(cofre.cifrar(fone));
        p.setStatus(StatusPaciente.ATIVO);
        p.setTerapeuta(tera);
        pacientes.save(p);
    }
}
