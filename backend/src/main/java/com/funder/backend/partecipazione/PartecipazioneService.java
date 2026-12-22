package com.funder.backend.partecipazione;

import com.funder.backend.comune.ErroreApplicazione;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** "Ci vado": le risposte alla domanda "chi viene?" che chi organizza può mettere in un evento. */
@Service
@RequiredArgsConstructor
public class PartecipazioneService {

    static final Set<String> RISPOSTE = Set.of("SI", "FORSE", "NO");
    /** Gli eventi senza una fine durano 6 ore (come nelle ricerche). */
    private static final String FINITO = "coalesce(e.fine, e.inizio + interval '6 hours') < now()";

    private final JdbcClient db;

    public record Partecipante(String username, String nome, String risposta) {
    }

    /** "partecipanti" solo per chi organizza e per l'admin, altrimenti null. */
    public record Situazione(boolean attiva, long vanno, long forse, long non, String mia,
                             List<Partecipante> partecipanti) {
    }

    private record Evento(long organizzatoreId, boolean visibile, boolean sospeso, boolean attiva, boolean finito) {
    }

    @Transactional(readOnly = true)
    public Situazione situazione(long eventoId, Long chi, boolean admin) {
        Evento evento = trova(eventoId, chi, admin);
        long[] conti = new long[3];
        db.sql("select risposta, count(*) from partecipazione where evento_id = ? group by risposta")
                .param(eventoId)
                .query((r, n) -> {
                    int posto = List.of("SI", "FORSE", "NO").indexOf(r.getString(1));
                    conti[posto] = r.getLong(2);
                    return null;
                }).list();
        String mia = chi == null ? null : db.sql("select risposta from partecipazione where evento_id = ? and account_id = ?")
                .params(eventoId, chi).query(String.class).optional().orElse(null);
        boolean vede = admin || (chi != null && chi == evento.organizzatoreId());
        List<Partecipante> partecipanti = !vede ? null : db.sql("""
                        select a.username, a.nome, p.risposta from partecipazione p join account a on a.id = p.account_id
                        where p.evento_id = ? and p.risposta <> 'NO'
                        order by p.risposta desc, p.aggiornato_il""")
                .param(eventoId)
                .query((r, n) -> new Partecipante(r.getString(1), r.getString(2), r.getString(3))).list();
        return new Situazione(evento.attiva(), conti[0], conti[1], conti[2], mia, partecipanti);
    }

    /** Una faccia tra "chi ci va": solo di chi ha scelto di mostrarsi (Impostazioni). */
    public record Faccia(String username, String nome, String foto) {
    }

    public record ChiCiVa(long totale, List<Faccia> persone) {
    }

    /** Quante persone ci vanno ("Ci vado" + iscritti) e le prime facce di chi ha scelto di farsi vedere. */
    @Transactional(readOnly = true)
    public ChiCiVa chiCiVa(long eventoId) {
        trova(eventoId, null, false);
        long totale = db.sql("""
                        select (select count(*) from partecipazione where evento_id = :e and risposta = 'SI')
                             + (select coalesce(sum(persone), 0) from iscrizione where evento_id = :e and not in_attesa)""")
                .param("e", eventoId).query(Long.class).single();
        List<Faccia> persone = db.sql("""
                        select a.username, a.nome, a.foto from account a
                        where a.mostra_partecipazioni and not a.sospeso and a.username is not null and a.id in (
                          select account_id from partecipazione where evento_id = :e and risposta = 'SI'
                          union select account_id from iscrizione where evento_id = :e and not in_attesa)
                        order by a.foto is null, a.id limit 6""")
                .param("e", eventoId)
                .query((r, n) -> new Faccia(r.getString(1), r.getString(2),
                        r.getString(3) == null ? null : "/media/" + r.getString(3)))
                .list();
        return new ChiCiVa(totale, persone);
    }

    @Transactional
    public void rispondi(long eventoId, long chi, String risposta) {
        if (risposta == null || !RISPOSTE.contains(risposta)) {
            throw ErroreApplicazione.datiNonValidi("RISPOSTA_NON_VALIDA", "Scegli una risposta", "risposta");
        }
        Evento evento = trovaPerRispondere(eventoId, chi);
        db.sql("""
                        insert into partecipazione (account_id, evento_id, risposta) values (?, ?, ?)
                        on conflict (account_id, evento_id) do update set risposta = excluded.risposta, aggiornato_il = now()""")
                .params(chi, eventoId, risposta).update();
    }

    @Transactional
    public void ritira(long eventoId, long chi) {
        trovaPerRispondere(eventoId, chi);
        db.sql("delete from partecipazione where account_id = ? and evento_id = ?").params(chi, eventoId).update();
    }

    private Evento trovaPerRispondere(long eventoId, long chi) {
        Evento evento = trova(eventoId, chi, false);
        if (!evento.attiva()) {
            throw ErroreApplicazione.conflitto("SONDAGGIO_NON_ATTIVO", "Per questo evento non si risponde", null);
        }
        if (evento.finito()) {
            throw ErroreApplicazione.conflitto("EVENTO_FINITO", "L'evento è già finito", null);
        }
        return evento;
    }

    /** Si vede solo ciò che è pubblico (o, per chi lo organizza e per l'admin, anche il resto). */
    private Evento trova(long eventoId, Long chi, boolean admin) {
        Evento evento = db.sql("""
                        select e.organizzatore_id, e.visibile, a.sospeso, e.chiedi_partecipazione, %s
                        from evento e join account a on a.id = e.organizzatore_id where e.id = ?""".formatted(FINITO))
                .param(eventoId)
                .query((r, n) -> new Evento(r.getLong(1), r.getBoolean(2), r.getBoolean(3), r.getBoolean(4), r.getBoolean(5)))
                .optional()
                .orElseThrow(PartecipazioneService::nonTrovato);
        boolean pubblico = evento.visibile() && !evento.sospeso();
        if (!pubblico && !admin && (chi == null || chi != evento.organizzatoreId())) {
            throw nonTrovato();
        }
        return evento;
    }

    private static ErroreApplicazione nonTrovato() {
        return ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
    }
}
