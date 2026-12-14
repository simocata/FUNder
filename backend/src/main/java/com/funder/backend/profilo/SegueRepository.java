package com.funder.backend.profilo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Chi segue chi (tabella "segue"). Solo quattro operazioni: niente entità, bastano poche query. */
@Repository
@RequiredArgsConstructor
class SegueRepository {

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
}
