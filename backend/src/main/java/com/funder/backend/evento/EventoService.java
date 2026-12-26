package com.funder.backend.evento;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.categoria.Categoria;
import com.funder.backend.categoria.CategoriaRepository;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.comune.Pagina;
import com.funder.backend.evento.dto.EventoRequest;
import com.funder.backend.foto.Foto;
import com.funder.backend.iscrizione.IscrizioneService;
import com.funder.backend.avvisi.AvvisiService;
import com.funder.backend.foto.FotoService;
import com.funder.backend.evento.dto.EventoResponse;
import com.funder.backend.recensioni.RecensioniService;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Le regole degli eventi: chi può pubblicare, date, categorie, limiti. */
@Service
@RequiredArgsConstructor
public class EventoService {

    static final int DIMENSIONE_PAGINA = 20;
    /** Quanti puntini al massimo sulla mappa di tutti gli eventi. */
    static final int MAX_PUNTI_MAPPA = 300;
    static final int NUMERO_SIMILI = 4;
    private static final java.time.ZoneId FUSO = java.time.ZoneId.of("Europe/Rome");
    /** Quanti eventi non ancora finiti può avere una persona alla volta. */
    static final int MAX_EVENTI_ATTIVI = 20;
    static final int MAX_FOTO = 3;
    static final double RAGGIO_PREDEFINITO_KM = 25;
    static final double RAGGIO_MASSIMO_KM = 200;
    static final Duration MASSIMO_ANTICIPO = Duration.ofDays(5 * 365);
    private static final Instant DATA_MINIMA = Instant.parse("1970-01-01T00:00:00Z");
    private static final Instant DATA_MASSIMA = Instant.parse("2200-01-01T00:00:00Z");

    private final EventoRepository eventoRepository;
    private final AccountRepository accountRepository;
    private final CategoriaRepository categoriaRepository;
    private final Clock orologio;
    private final FotoService fotoService;
    private final EventoRicercaVicina ricercaVicina;
    private final IscrizioneService iscrizioneService;
    private final AvvisiService avvisi;
    private final RecensioniService recensioni;

    /** L'elenco pubblico con i filtri: visibili e non ancora finiti, i più vicini nel tempo prima. */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> cerca(List<String> categorie, BigDecimal prezzoMax, Instant dal, Instant al,
                                        String parola, Double lat, Double lng, Double raggioKm, int pagina) {
        return cercaConDimensione(categorie, prezzoMax, dal, al, parola, lat, lng, raggioKm, pagina, DIMENSIONE_PAGINA);
    }

    /** Gli eventi per la vista a mappa: gli stessi filtri, ma tutti in una volta (fino a un massimo). */
    @Transactional(readOnly = true)
    public List<PuntoMappa> cercaPerMappa(List<String> categorie, BigDecimal prezzoMax, Instant dal, Instant al,
                                          String parola, Double lat, Double lng, Double raggioKm) {
        return cercaConDimensione(categorie, prezzoMax, dal, al, parola, lat, lng, raggioKm, 0, MAX_PUNTI_MAPPA)
                .contenuto().stream()
                .map(e -> new PuntoMappa(e.id(), e.titolo(), e.luogo(), e.inizio(), e.prezzo(), e.latitudine(), e.longitudine()))
                .toList();
    }

    public record PuntoMappa(long id, String titolo, String luogo, Instant inizio, BigDecimal prezzo, double latitudine,
                             double longitudine) {
    }

    /** Altri eventi in programma delle stesse categorie, i più vicini nel tempo. */
    @Transactional(readOnly = true)
    public List<EventoResponse> simili(long id) {
        Evento evento = trova(id);
        if (!evento.isVisibile() || evento.getOrganizzatore().isSospeso()) {
            throw nonTrovato();
        }
        List<String> categorie = evento.getCategorie().stream().map(Categoria::getSlug).toList();
        var filtri = EventoRicerca.visibiliERecenti(categorie, null, null, null, null, orologio.instant())
                .and((e, query, cb) -> cb.notEqual(e.get("id"), id));
        var ordine = PageRequest.of(0, NUMERO_SIMILI, Sort.by("inizio").ascending().and(Sort.by("id")));
        return eventoRepository.findAll(filtri, ordine).stream().map(EventoResponse::da).toList();
    }

    private Pagina<EventoResponse> cercaConDimensione(List<String> categorie, BigDecimal prezzoMax, Instant dal, Instant al,
                                                      String parolaScritta, Double lat, Double lng, Double raggioKm,
                                                      int pagina, int dimensione) {
        String parola = EventoRicerca.perLike(parolaScritta);
        controllaIstante(dal, "dal");
        controllaIstante(al, "al");
        if (dal != null && al != null && al.isBefore(dal)) {
            throw ErroreApplicazione.datiNonValidi("INTERVALLO_NON_VALIDO", "La data finale è prima di quella iniziale", "al");
        }
        if (lat != null || lng != null) {
            return cercaVicino(categorie, prezzoMax, dal, al, parola, lat, lng, raggioKm, pagina, dimensione);
        }
        var filtri = EventoRicerca.visibiliERecenti(categorie, prezzoMax, dal, al, parola, orologio.instant());
        var ordine = PageRequest.of(Pagina.numero(pagina), dimensione, Sort.by("inizio").ascending().and(Sort.by("id")));
        return Pagina.da(eventoRepository.findAll(filtri, ordine), EventoResponse::da);
    }

    /** Gli eventi in programma di uno o più organizzatori (per i profili e per "dai profili che segui"), per data. */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> inProgrammaDi(java.util.Collection<Long> organizzatori, int pagina) {
        int numero = Pagina.numero(pagina);
        if (organizzatori.isEmpty()) {
            return new Pagina<>(List.of(), numero, DIMENSIONE_PAGINA, 0, 0);
        }
        var ordine = PageRequest.of(numero, DIMENSIONE_PAGINA, Sort.by("inizio").ascending().and(Sort.by("id")));
        return Pagina.da(eventoRepository.findAll(EventoRicerca.inProgrammaDi(organizzatori, orologio.instant()), ordine),
                EventoResponse::da);
    }

    /** Ricerca con la posizione di chi cerca (mai salvata): vicini prima, entro raggioKm (default 25, massimo 200). */
    private Pagina<EventoResponse> cercaVicino(List<String> categorie, BigDecimal prezzoMax, Instant dal, Instant al,
                                               String parola, Double lat, Double lng, Double raggioKm, int pagina,
                                               int dimensione) {
        // Scritto "al contrario" apposta: così anche NaN (non è un numero) viene rifiutato
        if (lat == null || lng == null || !(lat >= -90 && lat <= 90) || !(lng >= -180 && lng <= 180)) {
            throw ErroreApplicazione.datiNonValidi("POSIZIONE_NON_VALIDA", "La posizione non è valida", "lat");
        }
        double raggio = raggioKm == null ? RAGGIO_PREDEFINITO_KM : raggioKm;
        if (!(raggio > 0) || raggio > RAGGIO_MASSIMO_KM) {
            throw ErroreApplicazione.datiNonValidi("RAGGIO_NON_VALIDO",
                    "Il raggio deve essere tra 0 e " + RAGGIO_MASSIMO_KM + " km", "raggioKm");
        }
        int numeroPagina = Pagina.numero(pagina);
        var risultato = ricercaVicina.cerca(categorie, prezzoMax, dal, al, parola, orologio.instant(), lat, lng, raggio,
                numeroPagina, dimensione);
        Map<Long, Evento> eventi = eventoRepository.findByIdIn(risultato.trovati().stream().map(t -> t.id()).toList())
                .stream().collect(Collectors.toMap(Evento::getId, e -> e));
        List<EventoResponse> contenuto = risultato.trovati().stream()
                .filter(t -> eventi.containsKey(t.id())) // cancellato nel frattempo
                .map(t -> EventoResponse.da(eventi.get(t.id()), t.distanzaMetri() / 1000.0))
                .toList();
        int totalePagine = (int) Math.ceil(risultato.totale() / (double) dimensione);
        return new Pagina<>(contenuto, numeroPagina, dimensione, risultato.totale(), totalePagine);
    }

    /** Il dettaglio. Un evento nascosto lo vedono solo chi lo ha creato e l'admin: per gli altri "non esiste". */
    @Transactional(readOnly = true)
    public EventoResponse dettaglio(long id, Long chiHaChiesto, boolean chiHaChiestoEAdmin) {
        Evento evento = trova(id);
        boolean pubblico = evento.isVisibile() && !evento.getOrganizzatore().isSospeso();
        if (!pubblico && !chiHaChiestoEAdmin && !èDi(evento, chiHaChiesto)) {
            throw nonTrovato();
        }
        return EventoResponse.da(evento);
    }

    /** I miei eventi (anche quelli nascosti), i più recenti prima. */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> mieiEventi(long accountId, int pagina) {
        var richiesta = PageRequest.of(Pagina.numero(pagina), DIMENSIONE_PAGINA);
        return Pagina.da(eventoRepository.findByOrganizzatoreIdOrderByInizioDesc(accountId, richiesta),
                EventoResponse::da);
    }

    @Transactional
    public EventoResponse crea(long accountId, EventoRequest richiesta, List<MultipartFile> nuoveFoto) {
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
        int volte = 1 + richiesta.ripetizioni(); // l'evento e le sue ripetizioni settimanali
        controllaLimiteEventi(accountId, adesso, volte);
        controllaNumeroFoto(0, nuoveFoto.size());
        ZonedDateTime inizio = richiesta.inizio().atZone(FUSO);
        if (inizio.plusWeeks(volte - 1).toInstant().isAfter(adesso.plus(MASSIMO_ANTICIPO))) {
            throw ErroreApplicazione.datiNonValidi("DATA_TROPPO_LONTANA",
                    "Le ripetizioni arrivano troppo lontano: puoi pubblicare eventi fino a 5 anni prima", "ripetizioni");
        }
        var fotoElaborate = fotoService.elabora(nuoveFoto); // una volta sola, anche se gli eventi sono 13
        EventoResponse primo = null;
        for (int i = 0; i < volte; i++) {
            Evento evento = new Evento(account);
            applica(evento, richiesta);
            // Una settimana dopo alla stessa ora sul muro (anche se cambia l'ora legale)
            evento.setInizio(inizio.plusWeeks(i).toInstant());
            if (richiesta.fine() != null) {
                evento.setFine(richiesta.fine().atZone(FUSO).plusWeeks(i).toInstant());
            }
            aggiungiFoto(evento, fotoService.salvaElaborate(fotoElaborate)); // ogni evento ha i suoi file: cancellarne uno non tocca gli altri
            EventoResponse salvato = EventoResponse.da(eventoRepository.save(evento));
            primo = primo == null ? salvato : primo;
        }
        avvisi.nuovoEvento(primo.id()); // chi segue riceve l'avviso una volta sola, anche per le ripetizioni
        return primo;
    }

    @Transactional
    public EventoResponse modifica(long id, long accountId, EventoRequest richiesta, List<Long> fotoDaTenere,
                                   List<MultipartFile> nuoveFoto) {
        Evento evento = trovaDelProprietario(id, accountId);
        Instant adesso = orologio.instant();
        boolean finito = finito(evento, adesso);
        boolean inizioCambiato = !stessoMinuto(richiesta.inizio(), evento.getInizio());
        boolean spostato = inizioCambiato || !stessoMinuto(richiesta.fine(), evento.getFine());
        // Iscritti e recensioni sono di quella volta: spostandolo diventerebbero di un evento nuovo
        if (finito && spostato) {
            throw ErroreApplicazione.conflitto("EVENTO_FINITO",
                    "L'evento è finito: la data non si cambia più. Per rifarlo usa «Duplica»", inizioCambiato ? "inizio" : "fine");
        }
        // Un evento già iniziato si può correggere, ma la data d'inizio non si può spostare nel passato
        if (inizioCambiato && richiesta.inizio().isBefore(adesso)) {
            throw ErroreApplicazione.datiNonValidi("DATA_NEL_PASSATO", "La data non può essere nel passato", "inizio");
        }
        controllaDate(richiesta);
        controllaLink(richiesta.linkEsterno());
        Set<Long> daTenere = new LinkedHashSet<>(fotoDaTenere);
        Set<Long> presenti = evento.getFoto().stream().map(Foto::getId).collect(Collectors.toSet());
        if (!presenti.containsAll(daTenere)) {
            throw ErroreApplicazione.datiNonValidi("FOTO_NON_VALIDA", "Una delle foto da tenere non fa parte dell'evento", "foto");
        }
        controllaNumeroFoto(daTenere.size(), nuoveFoto.size());
        if (richiesta.iscrizione()) {
            iscrizioneService.controllaNuoviPosti(id, richiesta.postiMassimi());
        } else if (evento.isIscrizioniAperte()) {
            iscrizioneService.chiudi(id, richiesta.togliIscritti());
        }
        String cambiamento = finito ? null : cambiamento(evento, richiesta); // a evento finito non interessa più a nessuno
        applica(evento, richiesta);
        // Più posti: chi era in lista d'attesa e ora ci sta viene iscritto (e avvisato)
        if (evento.isIscrizioniAperte()) {
            eventoRepository.flush();
            iscrizioneService.promuovi(evento.getId());
        }
        // Le foto non tenute si tolgono (i file solo dopo il commit); le nuove si aggiungono in coda
        List<String> daCancellare = new ArrayList<>();
        evento.getFoto().removeIf(f -> {
            boolean via = !daTenere.contains(f.getId());
            if (via) {
                daCancellare.add(f.getPercorso());
                daCancellare.add(f.getPercorsoMiniatura());
            }
            return via;
        });
        fotoService.cancellaDopoCommit(daCancellare);
        aggiungiFoto(evento, fotoService.salva(nuoveFoto));
        evento.setModificatoIl(orologio.instant());
        if (spostato) {
            eventoRepository.flush();
            avvisi.dataSpostata(evento.getId());
        }
        if (cambiamento != null) {
            eventoRepository.flush();
            avvisi.eventoCambiato(evento.getId(), cambiamento);
        }
        return EventoResponse.da(evento);
    }

    @Transactional
    public void cancella(long id, long accountId) {
        Evento evento = trovaDelProprietario(id, accountId);
        if (finito(evento, orologio.instant())) {
            recensioni.conserva(id);
        }
        elimina(evento);
    }

    /** L'admin cancella qualsiasi evento, e con lui le sue recensioni. */
    @Transactional
    public void cancellaComeAdmin(long id) {
        elimina(trova(id));
    }

    /** L'admin nasconde un evento (sparisce da elenchi e ricerche) o lo rimostra. */
    @Transactional
    public EventoResponse impostaVisibilita(long id, boolean visibile) {
        Evento evento = trova(id);
        evento.setVisibile(visibile);
        return EventoResponse.da(evento);
    }

    /** Tutti gli eventi, anche nascosti e finiti, i più recenti prima (solo per l'admin). */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> tuttiPerAdmin(int pagina) {
        var richiesta = PageRequest.of(Pagina.numero(pagina), DIMENSIONE_PAGINA, Sort.by("creatoIl").descending().and(Sort.by("id").descending()));
        return Pagina.da(eventoRepository.findAll(richiesta), EventoResponse::da);
    }

    @Transactional
    public void mettiCuore(long id, long accountId) {
        Evento evento = trova(id);
        boolean pubblico = evento.isVisibile() && !evento.getOrganizzatore().isSospeso();
        if (!pubblico && !èDi(evento, accountId)) {
            throw nonTrovato();
        }
        eventoRepository.metti(accountId, id);
    }

    @Transactional
    public void togliCuore(long id, long accountId) {
        eventoRepository.togli(accountId, id);
    }

    @Transactional(readOnly = true)
    public List<Long> idPreferiti(long accountId) {
        return eventoRepository.preferitiDi(accountId);
    }

    @Transactional(readOnly = true)
    public Pagina<EventoResponse> preferiti(long accountId, int pagina, boolean passati) {
        int numero = Pagina.numero(pagina);
        List<Long> ids = eventoRepository.preferitiDi(accountId);
        if (ids.isEmpty()) {
            return new Pagina<>(List.of(), numero, DIMENSIONE_PAGINA, 0, 0);
        }
        var richiesta = PageRequest.of(numero, DIMENSIONE_PAGINA);
        Instant adesso = orologio.instant();
        return Pagina.da(passati
                ? eventoRepository.visibiliPassatiTra(ids, adesso, richiesta)
                : eventoRepository.visibiliInArrivoTra(ids, adesso, richiesta), EventoResponse::da);
    }

    /** Quanti eventi in "I più popolari" e in "Per te". */
    static final int NUMERO_POPOLARI = 6;
    static final int NUMERO_PER_TE = 8;
    /** Punti minimi per essere "popolare" (es. 3 cuori, oppure un "Ci vado" e 10 visite). */
    static final int PUNTI_POPOLARE = 3;

    /** I più apprezzati dei prossimi 7 giorni (solo quelli con abbastanza punti: la lista può essere vuota). */
    @Transactional(readOnly = true)
    public List<EventoResponse> popolari() {
        Instant adesso = orologio.instant();
        return inOrdine(eventoRepository.idPopolari(adesso, adesso.plus(Duration.ofDays(7)), PUNTI_POPOLARE, NUMERO_POPOLARI));
    }

    /** Eventi delle categorie che piacciono a questa persona (vuoto se non ha ancora salvato niente). */
    @Transactional(readOnly = true)
    public List<EventoResponse> perTe(long accountId) {
        return inOrdine(eventoRepository.idPerTe(accountId, orologio.instant(), NUMERO_PER_TE));
    }

    /** Gli eventi già passati di un organizzatore (per il profilo). */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> passatiDi(long organizzatoreId, int pagina) {
        return Pagina.da(eventoRepository.passatiDi(organizzatoreId, orologio.instant(),
                PageRequest.of(Pagina.numero(pagina), DIMENSIONE_PAGINA)), EventoResponse::da);
    }

    private List<EventoResponse> inOrdine(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        var perId = eventoRepository.findByIdIn(ids).stream()
                .collect(Collectors.toMap(Evento::getId, e -> e));
        return ids.stream().map(perId::get).filter(java.util.Objects::nonNull).map(EventoResponse::da).toList();
    }

    /** Il proprietario dell'evento (o 404/403): per i messaggi e il check-in. */
    @Transactional(readOnly = true)
    public void controllaProprietario(long id, long accountId) {
        trovaDelProprietario(id, accountId);
    }

    /** 404 se l'evento non c'è. */
    @Transactional(readOnly = true)
    public void controllaEsiste(long id) {
        if (!eventoRepository.existsById(id)) {
            throw nonTrovato();
        }
    }

    /** Una visita in più alla pagina dell'evento. Chi lo organizza non si conta. */
    @Transactional
    public void visita(long id, Long chiGuarda) {
        if (!èDi(trova(id), chiGuarda) && eventoRepository.contaVisita(id) > 0) {
            eventoRepository.contaVisitaDiOggi(id);
        }
    }

    /** Cosa cambia per chi ci va (data, ora, luogo o prezzo); null se niente di importante. */
    private static String cambiamento(Evento evento, EventoRequest richiesta) {
        List<String> cose = new ArrayList<>();
        if (!stessoMinuto(richiesta.inizio(), evento.getInizio())) {
            cose.add("ora " + AVVISO_QUANDO.format(richiesta.inizio()));
        }
        if (!richiesta.luogo().equals(evento.getLuogo()) || !richiesta.indirizzo().equals(evento.getIndirizzo())) {
            cose.add("ora è a " + richiesta.luogo() + " (" + richiesta.indirizzo() + ")");
        }
        if (richiesta.prezzo().compareTo(evento.getPrezzo()) != 0) { // 10 e 10.00 sono lo stesso prezzo
            boolean gratis = richiesta.prezzo().signum() == 0;
            boolean eraGratis = evento.getPrezzo().signum() == 0;
            cose.add((gratis ? "ora è gratis" : "ora costa " + euro(richiesta.prezzo()))
                    + (eraGratis ? " (prima era gratis)" : " (prima " + euro(evento.getPrezzo()) + ")"));
        }
        return cose.isEmpty() ? null : String.join(", ", cose);
    }

    /** 12.5 → "12,50 €" */
    private static String euro(BigDecimal prezzo) {
        return java.text.NumberFormat.getCurrencyInstance(java.util.Locale.ITALY).format(prezzo);
    }

    private static final java.time.format.DateTimeFormatter AVVISO_QUANDO = java.time.format.DateTimeFormatter
            .ofPattern("EEEE d MMMM 'alle' HH:mm", java.util.Locale.ITALIAN).withZone(FUSO);

    private void elimina(Evento evento) {
        if (!finito(evento, orologio.instant())) { // "è stato cancellato", per una cosa già passata, confonde e basta
            avvisi.eventoCancellato(evento.getId()); // prima: dopo non si saprebbe più chi era interessato
        }
        List<String> file = evento.getFoto().stream()
                .flatMap(f -> java.util.stream.Stream.of(f.getPercorso(), f.getPercorsoMiniatura())).toList();
        eventoRepository.delete(evento);
        fotoService.cancellaDopoCommit(file);
    }

    // ── Piccoli aiuti ──

    /** Ogni evento ha da 1 a 3 foto (tra quelle tenute e quelle nuove). */
    private static void controllaNumeroFoto(int tenute, int nuove) {
        int totale = tenute + nuove;
        if (totale < 1) {
            throw ErroreApplicazione.datiNonValidi("FOTO_MANCANTI", "Aggiungi almeno una foto", "foto");
        }
        if (totale > MAX_FOTO) {
            throw ErroreApplicazione.datiNonValidi("TROPPE_FOTO", "Puoi mettere al massimo " + MAX_FOTO + " foto", "foto");
        }
    }

    private static void aggiungiFoto(Evento evento, List<FotoService.FotoSalvata> salvate) {
        int posizione = evento.getFoto().size();
        for (FotoService.FotoSalvata f : salvate) {
            evento.getFoto().add(new Foto(evento, f.percorso(), f.percorsoMiniatura(), posizione++));
        }
        // Dopo una rimozione le posizioni devono tornare 0, 1, 2 senza buchi
        for (int i = 0; i < evento.getFoto().size(); i++) {
            evento.getFoto().get(i).setPosizione(i);
        }
    }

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

    private void controllaLimiteEventi(long accountId, Instant adesso, int nuovi) {
        if (eventoRepository.contaAttivi(accountId, adesso) + nuovi > MAX_EVENTI_ATTIVI) {
            throw ErroreApplicazione.conflitto("TROPPI_EVENTI",
                    "Hai già " + MAX_EVENTI_ATTIVI + " eventi in programma: aspetta che finiscano o cancellane qualcuno", null);
        }
    }

    private static boolean finito(Evento evento, Instant adesso) {
        return evento.getTermine().isBefore(adesso);
    }

    /** Il sito manda ore e minuti: i secondi, se ci sono, non contano come un cambiamento. */
    private static boolean stessoMinuto(Instant uno, Instant altro) {
        return uno == null || altro == null ? uno == altro
                : uno.truncatedTo(ChronoUnit.MINUTES).equals(altro.truncatedTo(ChronoUnit.MINUTES));
    }

    /** Date fuori da ogni logica (anno 1 milione...) manderebbero in errore il database. */
    private static void controllaIstante(Instant istante, String campo) {
        if (istante != null && (istante.isBefore(DATA_MINIMA) || istante.isAfter(DATA_MASSIMA))) {
            throw ErroreApplicazione.datiNonValidi("DATA_NON_VALIDA", "La data non è valida", campo);
        }
    }

    private void controllaDate(EventoRequest richiesta) {
        controllaIstante(richiesta.inizio(), "inizio");
        controllaIstante(richiesta.fine(), "fine");
        if (richiesta.inizio().isAfter(orologio.instant().plus(MASSIMO_ANTICIPO))) {
            throw ErroreApplicazione.datiNonValidi("DATA_TROPPO_LONTANA",
                    "La data è troppo lontana: puoi pubblicare eventi fino a 5 anni prima", "inizio");
        }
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
        evento.setPostiLimitati(richiesta.postiLimitati());
        if (richiesta.chiediPartecipazione() && richiesta.iscrizione()) {
            throw ErroreApplicazione.datiNonValidi("SONDAGGIO_O_ISCRIZIONE", "Scegli il sondaggio oppure l'iscrizione, non entrambi", "iscrizione");
        }
        evento.setChiediPartecipazione(richiesta.chiediPartecipazione());
        evento.setIscrizioniAperte(richiesta.iscrizione());
        evento.setPostiMassimi(richiesta.postiMassimi());
        // Con un numero di posti, l'evento è "a posti limitati"
        evento.setPostiLimitati(richiesta.postiLimitati() || richiesta.postiMassimi() != null);
        evento.getCategorie().clear();
        evento.getCategorie().addAll(categorie);
    }
}
