package com.funder.backend.avvisi;

import com.funder.backend.comune.ErroreApplicazione;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * La campanella di un evento ("Avvisami se cambia"): se è accesa arriva un avviso quando l'evento cambia data,
 * ora, luogo o prezzo, o viene cancellato.
 * <p>
 * Nella tabella campanella_evento c'è una riga solo se la persona ha toccato la campanella. Senza riga è accesa
 * per chi ha messo il cuore o ha risposto "Ci vado"/"Forse". Chi è iscritto riceve comunque gli avvisi sui
 * cambiamenti (vedi AvvisiService), anche con la campanella spenta.
 */
@Service
@RequiredArgsConstructor
public class CampanellaEventoService {

    /** Condizione SQL: la campanella dell'account "a" sull'evento :evento è accesa (esplicita o di base). */
    static final String ACCESA = """
            coalesce(
              (select c.attiva from campanella_evento c where c.account_id = a.id and c.evento_id = :evento),
              a.id in (select account_id from preferito where evento_id = :evento
                       union select account_id from partecipazione where evento_id = :evento and risposta in ('SI', 'FORSE')))""";

    private final JdbcClient db;

    public record Stato(boolean attiva, boolean iscritto) {
    }

    @Transactional(readOnly = true)
    public Stato stato(long eventoId, long chi) {
        controllaEvento(eventoId, chi);
        boolean attiva = db.sql("select " + ACCESA + " from account a where a.id = :io")
                .param("evento", eventoId).param("io", chi).query(Boolean.class).single();
        boolean iscritto = db.sql("select exists (select 1 from iscrizione where evento_id = ? and account_id = ?)")
                .params(eventoId, chi).query(Boolean.class).single();
        return new Stato(attiva, iscritto);
    }

    @Transactional
    public Stato cambia(long eventoId, long chi, boolean attiva) {
        controllaEvento(eventoId, chi);
        db.sql("""
                        insert into campanella_evento (account_id, evento_id, attiva) values (?, ?, ?)
                        on conflict (account_id, evento_id) do update set attiva = excluded.attiva, cambiata_il = now()""")
                .params(chi, eventoId, attiva).update();
        return stato(eventoId, chi);
    }

    /** L'evento deve esistere ed essere visibile; chi lo organizza non ha la campanella sul proprio evento. */
    private void controllaEvento(long eventoId, long chi) {
        Long organizzatore = db.sql("""
                        select e.organizzatore_id from evento e join account a on a.id = e.organizzatore_id
                        where e.id = ? and e.visibile and not a.sospeso""")
                .param(eventoId).query(Long.class).optional()
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste"));
        if (organizzatore == chi) {
            throw ErroreApplicazione.datiNonValidi("EVENTO_TUO", "È un tuo evento: gli avvisi servono a chi partecipa", null);
        }
    }
}
