package com.funder.backend.admin;

import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** I numeri dei grafici: un periodo di N giorni che finisce oggi, confrontato con gli N giorni prima. */
@Service
@RequiredArgsConstructor
public class StatisticheService {

    /** "Oggi" secondo l'ora italiana, anche se il server è altrove. */
    private static final String OGGI = "(now() at time zone 'Europe/Rome')::date";

    private final JdbcClient db;

    public record Giorno(LocalDate giorno, long visite, long utenti, long eventi, long cuori) {
    }

    public record Totali(long visite, long utenti, long eventi, long cuori) {
    }

    public record EventoVisto(long id, String titolo, long visite) {
    }

    public record CategoriaVista(String nome, long visite) {
    }

    public record Statistiche(List<Giorno> serie, Totali precedente, List<EventoVisto> eventiPiuVisti,
                              List<CategoriaVista> categorie) {
    }

    @Transactional(readOnly = true)
    public Statistiche statistiche(int richiesti) {
        int giorni = Math.clamp(richiesti, 7, 90);
        List<Giorno> tutti = db.sql("""
                        with date as (select %1$s - n as giorno from generate_series(0, :ultimo) n),
                        visite as (select giorno, sum(conteggio) n from visita_giorno group by giorno),
                        utenti as (select (creato_il at time zone 'Europe/Rome')::date giorno, count(*) n from account group by 1),
                        eventi as (select (creato_il at time zone 'Europe/Rome')::date giorno, count(*) n from evento group by 1),
                        cuori as (select (creato_il at time zone 'Europe/Rome')::date giorno, count(*) n from preferito group by 1)
                        select d.giorno, coalesce(v.n, 0), coalesce(u.n, 0), coalesce(e.n, 0), coalesce(c.n, 0)
                        from date d
                        left join visite v using (giorno) left join utenti u using (giorno)
                        left join eventi e using (giorno) left join cuori c using (giorno)
                        order by d.giorno""".formatted(OGGI))
                .param("ultimo", giorni * 2 - 1)
                .query((r, n) -> new Giorno(r.getObject(1, LocalDate.class), r.getLong(2), r.getLong(3), r.getLong(4),
                        r.getLong(5)))
                .list();
        List<Giorno> prima = tutti.subList(0, giorni);
        Totali precedente = new Totali(
                prima.stream().mapToLong(Giorno::visite).sum(), prima.stream().mapToLong(Giorno::utenti).sum(),
                prima.stream().mapToLong(Giorno::eventi).sum(), prima.stream().mapToLong(Giorno::cuori).sum());

        List<EventoVisto> piuVisti = db.sql("""
                        select e.id, e.titolo, sum(v.conteggio) n from visita_giorno v join evento e on e.id = v.evento_id
                        where v.giorno > %s - :giorni group by e.id order by n desc, e.id limit 5""".formatted(OGGI))
                .param("giorni", giorni)
                .query((r, n) -> new EventoVisto(r.getLong(1), r.getString(2), r.getLong(3)))
                .list();
        List<CategoriaVista> categorie = db.sql("""
                        select c.nome, sum(v.conteggio) n from visita_giorno v
                        join evento_categoria ec on ec.evento_id = v.evento_id join categoria c on c.id = ec.categoria_id
                        where v.giorno > %s - :giorni group by c.id order by n desc, c.nome limit 6""".formatted(OGGI))
                .param("giorni", giorni)
                .query((r, n) -> new CategoriaVista(r.getString(1), r.getLong(2)))
                .list();
        return new Statistiche(List.copyOf(tutti.subList(giorni, tutti.size())), precedente, piuVisti, categorie);
    }
}
