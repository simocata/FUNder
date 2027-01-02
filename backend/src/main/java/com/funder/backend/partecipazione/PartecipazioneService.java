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

    /** seguiti: le persone che io seguo e ci vanno (solo da loggati, solo chi ha scelto di farsi vedere). */
    public record ChiCiVa(long totale, List<Faccia> persone, List<Faccia> seguiti) {
    }

    /** Condizione SQL: l'account "a" ci va all'evento :e ("Ci vado" o iscritto, non in lista d'attesa). */
    private static final String CI_VA = """
            a.id in (select account_id from partecipazione where evento_id = :e and risposta = 'SI'
                     union select account_id from iscrizione where evento_id = :e and not in_attesa)""";

    /** Quante persone ci vanno ("Ci vado" + iscritti) e le prime facce di chi ha scelto di farsi vedere. */
    @Transactional(readOnly = true)
    public ChiCiVa chiCiVa(long eventoId, Long io) {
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
        List<Faccia> seguiti = io == null ? List.of() : db.sql("""
                        select a.username, a.nome, a.foto from account a join segue s on s.seguito_id = a.id and s.seguace_id = :io
                        where a.mostra_partecipazioni and not a.sospeso and a.username is not null and\s""" + CI_VA + """
                        order by a.foto is null, s.creato_il desc limit 20""")
                .param("e", eventoId).param("io", io).query(this::faccia).list();
        return new ChiCiVa(totale, persone, seguiti);
    }

    /** Quanti eventi guardare al massimo per "ci vanno persone che segui" sulle schede. */
    static final int MAX_EVENTI_SEGUITI = 300;

    /**
     * Per le schede: evento → fino a 3 persone che seguo e ci vanno, per gli eventi non ancora finiti.
     * Solo chi ha scelto di farsi vedere (mostra_partecipazioni).
     */
    @Transactional(readOnly = true)
    public java.util.Map<Long, List<Faccia>> seguitiCheCiVanno(long io) {
        java.util.Map<Long, List<Faccia>> risultato = new java.util.LinkedHashMap<>();
        db.sql("""
                        select evento_id, username, nome, foto from (
                          select x.evento_id, a.username, a.nome, a.foto,
                                 row_number() over (partition by x.evento_id order by a.foto is null, a.id) as posto
                          from (select account_id, evento_id from partecipazione where risposta = 'SI'
                                union select account_id, evento_id from iscrizione where not in_attesa) x
                          join segue s on s.seguito_id = x.account_id and s.seguace_id = :io
                          join account a on a.id = x.account_id
                          join evento e on e.id = x.evento_id
                          join account o on o.id = e.organizzatore_id
                          where a.mostra_partecipazioni and not a.sospeso and a.username is not null
                            and e.visibile and not o.sospeso and e.termine >= now()) t
                        where posto <= 3
                        order by evento_id
                        limit %d""".formatted(MAX_EVENTI_SEGUITI * 3))
                .param("io", io)
                .query((r, n) -> {
                    risultato.computeIfAbsent(r.getLong(1), k -> new java.util.ArrayList<>())
                            .add(new Faccia(r.getString(2), r.getString(3), r.getString(4) == null ? null : "/media/" + r.getString(4)));
                    return null;
                }).list();
        return risultato;
    }

    private Faccia faccia(java.sql.ResultSet r, int n) throws java.sql.SQLException {
        return new Faccia(r.getString(1), r.getString(2), r.getString(3) == null ? null : "/media/" + r.getString(3));
    }

    @Transactional
    public void rispondi(long eventoId, long chi, String risposta) {
        if (risposta == null || !RISPOSTE.contains(risposta)) {
            throw ErroreApplicazione.datiNonValidi("RISPOSTA_NON_VALIDA", "Scegli una risposta", "risposta");
        }
        trovaPerRispondere(eventoId, chi);
        boolean emailConfermata = db.sql("select email_verificata from account where id = ?")
                .param(chi).query(Boolean.class).optional().orElse(false);
        if (!emailConfermata) { // chi organizza conta su questi numeri: non li devono fare account inventati
            throw ErroreApplicazione.vietato("EMAIL_NON_VERIFICATA", "Conferma la tua email prima di rispondere");
        }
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
                        select e.organizzatore_id, e.visibile, a.sospeso, e.chiedi_partecipazione, e.termine < now()
                        from evento e join account a on a.id = e.organizzatore_id where e.id = ?""")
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
