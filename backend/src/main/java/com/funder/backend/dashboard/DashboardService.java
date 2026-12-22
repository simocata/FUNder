package com.funder.backend.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** I numeri dei propri eventi, per chi li pubblica: un periodo di N giorni che finisce oggi, confrontato con i N prima. */
@Service
@RequiredArgsConstructor
public class DashboardService {

    /** "Oggi" secondo l'ora italiana, anche se il server è altrove. */
    private static final String OGGI = "(now() at time zone 'Europe/Rome')::date";

    private final JdbcClient db;

    public record Giorno(LocalDate giorno, long visite, long cuori, long vanno) {
    }

    public record Totali(long visite, long cuori, long vanno) {
    }

    public record EventoSeguito(long id, String titolo, Instant inizio, boolean visibile, boolean finito,
                                boolean chiediPartecipazione, boolean iscrizioniAperte, Integer postiMassimi,
                                long iscritti, long inAttesa, long visite, long visiteNelPeriodo, long cuori,
                                long vanno, long forse, long non) {
    }

    public record Dashboard(List<Giorno> serie, Totali precedente, List<EventoSeguito> eventi) {
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(long accountId, int richiesti) {
        int giorni = Math.clamp(richiesti, 7, 90);
        List<Giorno> tutti = db.sql("""
                        with miei as (select id from evento where organizzatore_id = :io),
                        date as (select %1$s - n as giorno from generate_series(0, :ultimo) n),
                        visite as (select giorno, sum(conteggio) n from visita_giorno
                                   where evento_id in (select id from miei) group by giorno),
                        cuori as (select (creato_il at time zone 'Europe/Rome')::date giorno, count(*) n from preferito
                                  where evento_id in (select id from miei) group by 1),
                        vanno as (select (aggiornato_il at time zone 'Europe/Rome')::date giorno, count(*) n from partecipazione
                                  where risposta = 'SI' and evento_id in (select id from miei) group by 1)
                        select d.giorno, coalesce(v.n, 0), coalesce(c.n, 0), coalesce(p.n, 0)
                        from date d left join visite v using (giorno) left join cuori c using (giorno)
                        left join vanno p using (giorno) order by d.giorno""".formatted(OGGI))
                .param("io", accountId)
                .param("ultimo", giorni * 2 - 1)
                .query((r, n) -> new Giorno(r.getObject(1, LocalDate.class), r.getLong(2), r.getLong(3), r.getLong(4)))
                .list();
        List<Giorno> prima = tutti.subList(0, giorni);
        Totali precedente = new Totali(prima.stream().mapToLong(Giorno::visite).sum(),
                prima.stream().mapToLong(Giorno::cuori).sum(), prima.stream().mapToLong(Giorno::vanno).sum());

        List<EventoSeguito> eventi = db.sql("""
                        select e.id, e.titolo, e.inizio, e.visibile,
                               coalesce(e.fine, e.inizio + interval '6 hours') < now() as finito,
                               e.chiedi_partecipazione, e.iscrizioni_aperte, e.posti_massimi,
                               coalesce((select sum(i.persone) from iscrizione i where i.evento_id = e.id and not i.in_attesa), 0),
                               (select count(*) from iscrizione i where i.evento_id = e.id and i.in_attesa),
                               e.visite,
                               coalesce((select sum(v.conteggio) from visita_giorno v
                                         where v.evento_id = e.id and v.giorno > %s - :giorni), 0),
                               (select count(*) from preferito p where p.evento_id = e.id),
                               (select count(*) from partecipazione p where p.evento_id = e.id and p.risposta = 'SI'),
                               (select count(*) from partecipazione p where p.evento_id = e.id and p.risposta = 'FORSE'),
                               (select count(*) from partecipazione p where p.evento_id = e.id and p.risposta = 'NO')
                        from evento e where e.organizzatore_id = :io
                        order by finito, (case when coalesce(e.fine, e.inizio + interval '6 hours') < now()
                                               then -extract(epoch from e.inizio) else extract(epoch from e.inizio) end)
                        limit 100""".formatted(OGGI))
                .param("io", accountId).param("giorni", giorni)
                .query((r, n) -> new EventoSeguito(r.getLong(1), r.getString(2), r.getObject(3, java.time.OffsetDateTime.class).toInstant(),
                        r.getBoolean(4), r.getBoolean(5), r.getBoolean(6), r.getBoolean(7), (Integer) r.getObject(8),
                        r.getLong(9), r.getLong(10), r.getLong(11), r.getLong(12), r.getLong(13), r.getLong(14),
                        r.getLong(15), r.getLong(16)))
                .list();
        return new Dashboard(List.copyOf(tutti.subList(giorni, tutti.size())), precedente, eventi);
    }
}
