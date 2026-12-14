package com.funder.backend.evento;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.categoria.Categoria;
import com.funder.backend.categoria.CategoriaRepository;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.comune.Pagina;
import com.funder.backend.evento.dto.EventoRequest;
import com.funder.backend.evento.dto.EventoResponse;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Le regole degli eventi: chi può pubblicare, date, categorie, limiti. */
@Service
@RequiredArgsConstructor
public class EventoService {

    static final int DIMENSIONE_PAGINA = 20;
    /** Quanti eventi non ancora finiti può avere una persona alla volta. */
    static final int MAX_EVENTI_ATTIVI = 20;

    private final EventoRepository eventoRepository;
    private final AccountRepository accountRepository;
    private final CategoriaRepository categoriaRepository;
    private final Clock orologio;

    /** L'elenco pubblico con i filtri: visibili e non ancora finiti, i più vicini nel tempo prima. */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> cerca(List<String> categorie, BigDecimal prezzoMax, Instant dal, Instant al,
                                        int pagina) {
        if (dal != null && al != null && al.isBefore(dal)) {
            throw ErroreApplicazione.datiNonValidi("INTERVALLO_NON_VALIDO", "La data finale è prima di quella iniziale", "al");
        }
        var filtri = EventoRicerca.visibiliERecenti(categorie, prezzoMax, dal, al, orologio.instant());
        var ordine = PageRequest.of(Math.max(pagina, 0), DIMENSIONE_PAGINA, Sort.by("inizio").ascending().and(Sort.by("id")));
        return Pagina.da(eventoRepository.findAll(filtri, ordine), EventoResponse::da);
    }

    /** Il dettaglio. Un evento nascosto lo vedono solo chi lo ha creato e l'admin: per gli altri "non esiste". */
    @Transactional(readOnly = true)
    public EventoResponse dettaglio(long id, Long chiHaChiesto, boolean chiHaChiestoEAdmin) {
        Evento evento = trova(id);
        if (!evento.isVisibile() && !chiHaChiestoEAdmin && !èDi(evento, chiHaChiesto)) {
            throw nonTrovato();
        }
        return EventoResponse.da(evento);
    }

    /** I miei eventi (anche quelli nascosti), i più recenti prima. */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> mieiEventi(long accountId, int pagina) {
        var richiesta = PageRequest.of(Math.max(pagina, 0), DIMENSIONE_PAGINA);
        return Pagina.da(eventoRepository.findByOrganizzatoreIdOrderByInizioDesc(accountId, richiesta),
                EventoResponse::da);
    }

    @Transactional
    public EventoResponse crea(long accountId, EventoRequest richiesta) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> ErroreApplicazione.nonAutenticato("SESSIONE_NON_VALIDA", "Devi accedere per continuare"));
        if (!account.isEmailVerificata()) {
            throw ErroreApplicazione.vietato("EMAIL_NON_VERIFICATA",
                    "Conferma la tua email prima di pubblicare un evento");
        }
        Instant adesso = orologio.instant();
        if (richiesta.inizio().isBefore(adesso)) {
            throw ErroreApplicazione.datiNonValidi("DATA_NEL_PASSATO", "La data non può essere nel passato", "inizio");
        }
        controllaDate(richiesta);
        controllaLink(richiesta.linkEsterno());
        if (eventoRepository.contaAttivi(accountId, adesso) >= MAX_EVENTI_ATTIVI) {
            throw ErroreApplicazione.conflitto("TROPPI_EVENTI",
                    "Hai già " + MAX_EVENTI_ATTIVI + " eventi in programma: aspetta che finiscano o cancellane qualcuno", null);
        }
        Evento evento = new Evento(account);
        applica(evento, richiesta);
        return EventoResponse.da(eventoRepository.save(evento));
    }

    @Transactional
    public EventoResponse modifica(long id, long accountId, EventoRequest richiesta) {
        Evento evento = trovaDelProprietario(id, accountId);
        // Un evento già iniziato si può correggere, ma la data d'inizio non si può spostare nel passato
        if (richiesta.inizio().isBefore(orologio.instant()) && !richiesta.inizio().equals(evento.getInizio())) {
            throw ErroreApplicazione.datiNonValidi("DATA_NEL_PASSATO", "La data non può essere nel passato", "inizio");
        }
        controllaDate(richiesta);
        controllaLink(richiesta.linkEsterno());
        applica(evento, richiesta);
        evento.setModificatoIl(orologio.instant());
        return EventoResponse.da(evento);
    }

    @Transactional
    public void cancella(long id, long accountId) {
        eventoRepository.delete(trovaDelProprietario(id, accountId));
    }

    // ── Piccoli aiuti ──

    private Evento trova(long id) {
        return eventoRepository.findWithOrganizzatoreById(id).orElseThrow(EventoService::nonTrovato);
    }

    /** Evento da modificare o cancellare: se è di un altro, 403 (o 404 se per gli altri non esiste neppure). */
    private Evento trovaDelProprietario(long id, long accountId) {
        Evento evento = trova(id);
        if (!èDi(evento, accountId)) {
            if (!evento.isVisibile()) {
                throw nonTrovato();
            }
            throw ErroreApplicazione.vietato("NON_TUO", "Puoi modificare solo i tuoi eventi");
        }
        return evento;
    }

    private static boolean èDi(Evento evento, Long accountId) {
        return accountId != null && evento.getOrganizzatore().getId().equals(accountId);
    }

    private static ErroreApplicazione nonTrovato() {
        return ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
    }

    private static void controllaDate(EventoRequest richiesta) {
        if (richiesta.fine() != null && richiesta.fine().isBefore(richiesta.inizio())) {
            throw ErroreApplicazione.datiNonValidi("FINE_PRIMA_DELL_INIZIO",
                    "La fine non può essere prima dell'inizio", "fine");
        }
    }

    /** Il link esterno deve essere un indirizzo web (http o https): niente "javascript:" e simili. */
    private static void controllaLink(String link) {
        if (link == null) {
            return;
        }
        try {
            URI uri = new URI(link);
            boolean web = ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
            if (web) {
                return;
            }
        } catch (URISyntaxException e) {
            // cade nell'errore qui sotto
        }
        throw ErroreApplicazione.datiNonValidi("LINK_NON_VALIDO",
                "Il link deve essere un indirizzo web che inizia con http:// o https://", "linkEsterno");
    }

    private void applica(Evento evento, EventoRequest richiesta) {
        Set<Long> richieste = new HashSet<>(richiesta.categorie());
        List<Categoria> categorie = categoriaRepository.findByIdInAndAttivaTrue(richieste);
        if (categorie.size() != richieste.size()) {
            throw ErroreApplicazione.datiNonValidi("CATEGORIA_NON_VALIDA",
                    "Una delle categorie scelte non esiste o non è più disponibile", "categorie");
        }
        evento.setTitolo(richiesta.titolo());
        evento.setDescrizione(richiesta.descrizione());
        evento.setInizio(richiesta.inizio());
        evento.setFine(richiesta.fine());
        evento.setLuogo(richiesta.luogo());
        evento.setIndirizzo(richiesta.indirizzo());
        evento.setLatitudine(richiesta.latitudine());
        evento.setLongitudine(richiesta.longitudine());
        evento.setPrezzo(richiesta.prezzo());
        evento.setLinkEsterno(richiesta.linkEsterno());
        evento.getCategorie().clear();
        evento.getCategorie().addAll(categorie);
    }
}
