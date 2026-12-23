package com.funder.backend.profilo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Chi segue chi (tabella "segue"), con la campanella per profilo. Niente entità, bastano poche query. */
@Repository
@RequiredArgsConstructor
public class SegueRepository {

    /** Quanti profili si possono seguire al massimo (e quindi caricare per la sezione "dai profili che segui"). */
    static final int MAX_SEGUITI = 1000;

    private final JdbcClient jdbc;

    boolean segue(long seguaceId, long seguitoId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM segue WHERE seguace_id = ? AND seguito_id = ?)")
                .params(seguaceId, seguitoId).query(Boolean.class).single();
    }

    /** Segue; se già lo segue non cambia niente. */
    void segui(long seguaceId, long seguitoId) {
        jdbc.sql("INSERT INTO segue (seguace_id, seguito_id) VALUES (?, ?) ON CONFLICT DO NOTHING")
                .params(seguaceId, seguitoId).update();
    }

    /** La campanella su un profilo seguito (null se non lo segue). */
    Boolean campanella(long seguaceId, long seguitoId) {
        return jdbc.sql("SELECT campanella FROM segue WHERE seguace_id = ? AND seguito_id = ?")
                .params(seguaceId, seguitoId).query(Boolean.class).optional().orElse(null);
    }

    void cambiaCampanella(long seguaceId, long seguitoId, boolean accesa) {
        jdbc.sql("UPDATE segue SET campanella = ? WHERE seguace_id = ? AND seguito_id = ?")
                .params(accesa, seguaceId, seguitoId).update();
    }

    void nonSeguire(long seguaceId, long seguitoId) {
        jdbc.sql("DELETE FROM segue WHERE seguace_id = ? AND seguito_id = ?").params(seguaceId, seguitoId).update();
    }

    long contaSeguaci(long accountId) {
        return jdbc.sql("SELECT count(*) FROM segue WHERE seguito_id = ?").param(accountId).query(Long.class).single();
    }

    long contaSeguiti(long accountId) {
        return jdbc.sql("SELECT count(*) FROM segue WHERE seguace_id = ?").param(accountId).query(Long.class).single();
    }

    List<Long> idSeguiti(long seguaceId) {
        return jdbc.sql("SELECT seguito_id FROM segue WHERE seguace_id = ? ORDER BY creato_il DESC LIMIT " + MAX_SEGUITI)
                .param(seguaceId).query(Long.class).list();
    }

    /** Un profilo in un elenco (seguaci, seguiti). */
    public record ProfiloBreve(String username, String nome, String foto, boolean verificato) {
    }

    /** Quanti nomi si mostrano negli elenchi di seguaci e seguiti. */
    static final int MAX_IN_ELENCO = 200;

    List<ProfiloBreve> seguaci(long accountId) {
        return elenco("s.seguito_id = ? and a.id = s.seguace_id", accountId);
    }

    List<ProfiloBreve> seguiti(long accountId) {
        return elenco("s.seguace_id = ? and a.id = s.seguito_id", accountId);
    }

    private List<ProfiloBreve> elenco(String condizione, long accountId) {
        return jdbc.sql("""
                        SELECT a.username, a.nome, a.foto, a.verificato FROM segue s JOIN account a ON %s
                        WHERE NOT a.sospeso AND a.registrazione_completata
                        ORDER BY s.creato_il DESC LIMIT %d""".formatted(condizione, MAX_IN_ELENCO))
                .param(accountId)
                .query((r, n) -> new ProfiloBreve(r.getString(1), r.getString(2),
                        r.getString(3) == null ? null : "/media/" + r.getString(3), r.getBoolean(4)))
                .list();
    }

    /** Quanti eventi visibili ha pubblicato in tutto (passati compresi). */
    long contaEventi(long accountId) {
        return jdbc.sql("SELECT count(*) FROM evento WHERE organizzatore_id = ? AND visibile").param(accountId)
                .query(Long.class).single();
    }

    /** Le 3 categorie che usa di più nei suoi eventi. */
    List<String> categoriePrincipali(long accountId) {
        return jdbc.sql("""
                        SELECT c.nome FROM evento e JOIN evento_categoria ec ON ec.evento_id = e.id
                        JOIN categoria c ON c.id = ec.categoria_id
                        WHERE e.organizzatore_id = ? AND e.visibile
                        GROUP BY c.nome ORDER BY count(*) DESC, c.nome LIMIT 3""")
                .param(accountId).query(String.class).list();
    }
}
