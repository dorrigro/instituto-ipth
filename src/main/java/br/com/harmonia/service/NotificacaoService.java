package br.com.harmonia.service;

import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusSessao;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class NotificacaoService {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final List<StatusSessao> FORA = List.of(
            StatusSessao.CANCELADA, StatusSessao.REMARCADA, StatusSessao.FALTA);

    private final SessaoRepository sessoes;
    private final SessaoAtual sessao;

    public NotificacaoService(SessaoRepository sessoes, SessaoAtual sessao) {
        this.sessoes = sessoes;
        this.sessao = sessao;
    }

    @Transactional(readOnly = true)
    public List<Item> daConta() {
        Usuario eu = sessao.obrigatorio();
        if (!eu.isNotificacoesAtivas()) {
            return List.of();
        }
        LocalDate hoje = LocalDate.now(ZONE);
        List<Item> out = new ArrayList<>();
        if (eu.isNotifTerapia()) {
            terapiasDoDia(eu, hoje, out);
        }
        if (eu.isNotifFinanceiro() && (eu.getPapel() == Papel.ADMINISTRADOR || eu.getPapel() == Papel.FINANCEIRO)) {
            checagem(hoje, out);
        }
        if (eu.isNotifRecepcao()) {
            confirmarAmanha(hoje, out);
        }
        if (out.size() > 20) {
            return out.subList(0, 20);
        }
        return out;
    }

    private void terapiasDoDia(Usuario eu, LocalDate hoje, List<Item> out) {
        Instant de = hoje.atStartOfDay(ZONE).toInstant();
        Instant ate = hoje.plusDays(1).atStartOfDay(ZONE).toInstant();
        List<Sessao> lista = eu.getPapel() == Papel.TERAPEUTA
                ? sessoes.findByTerapeutaIdAndInicioBetweenOrderByInicioAsc(eu.getId(), de, ate)
                : sessoes.findByInicioBetweenOrderByInicioAsc(de, ate);
        int n = 0;
        for (Sessao s : lista) {
            if (n >= 8) {
                break;
            }
            if (FORA.contains(s.getStatus())) {
                continue;
            }
            Item item = new Item();
            item.tipo = "Terapia";
            item.titulo = s.getPaciente().getNomeCompleto();
            item.detalhe = hora(s) + " · " + s.getStatus().getRotulo();
            item.href = "/agenda?data=" + hoje;
            out.add(item);
            n++;
        }
    }

    private void checagem(LocalDate hoje, List<Item> out) {
        Instant de = hoje.minusDays(14).atStartOfDay(ZONE).toInstant();
        Instant ate = hoje.plusDays(1).atStartOfDay(ZONE).toInstant();
        int n = 0;
        for (Sessao s : sessoes.findByInicioBetweenOrderByInicioAsc(de, ate)) {
            if (n >= 8) {
                break;
            }
            if (s.isPago() || FORA.contains(s.getStatus())) {
                continue;
            }
            Item item = new Item();
            item.tipo = "Checagem";
            item.titulo = s.getPaciente().getNomeCompleto();
            item.detalhe = "Pagamento a conferir · " + diaHora(s);
            item.href = "/financeiro";
            out.add(item);
            n++;
        }
    }

    private void confirmarAmanha(LocalDate hoje, List<Item> out) {
        LocalDate amanha = hoje.plusDays(1);
        Instant de = amanha.atStartOfDay(ZONE).toInstant();
        Instant ate = amanha.plusDays(1).atStartOfDay(ZONE).toInstant();
        int n = 0;
        for (Sessao s : sessoes.findByInicioBetweenOrderByInicioAsc(de, ate)) {
            if (n >= 8) {
                break;
            }
            if (s.getStatus() != StatusSessao.AGENDADA) {
                continue;
            }
            Item item = new Item();
            item.tipo = "Confirmar";
            item.titulo = s.getPaciente().getNomeCompleto();
            item.detalhe = "Sessão amanhã às " + hora(s) + " · " + s.getTerapeuta().getNomeCompleto();
            item.href = "/agenda?data=" + amanha;
            out.add(item);
            n++;
        }
    }

    private static String hora(Sessao s) {
        LocalDateTime t = s.getInicioLocal();
        return t == null ? "—" : t.format(HORA);
    }

    private static String diaHora(Sessao s) {
        LocalDateTime t = s.getInicioLocal();
        return t == null ? "—" : t.format(DIA) + " " + t.format(HORA);
    }

    public static class Item {
        public String tipo;
        public String titulo;
        public String detalhe;
        public String href;

        public String getTipo() { return tipo; }
        public String getTitulo() { return titulo; }
        public String getDetalhe() { return detalhe; }
        public String getHref() { return href; }
    }
}
