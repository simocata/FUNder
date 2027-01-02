package com.funder.backend.profilo;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.account.RegoleUsername;
import com.funder.backend.account.Ruolo;
import com.funder.backend.account.UsernameService;
import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.avvisi.AvvisiService;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.comune.Pagina;
import com.funder.backend.evento.EventoService;
import com.funder.backend.evento.dto.EventoResponse;
import com.funder.backend.foto.Foto;
import com.funder.backend.foto.FotoRepository;
import com.funder.backend.foto.FotoService;
import com.funder.backend.iscrizione.IscrizioneService;
import com.funder.backend.profilo.dto.ProfiloRequest;
import com.funder.backend.profilo.dto.ProfiloResponse;
import com.funder.backend.sicurezza.GestoreSessione;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/** Profili pubblici, "segui / non seguire più", modifica del proprio profilo, foto profilo, eliminazione dell'account. */
@Service
@RequiredArgsConstructor
public class ProfiloService {

    private final AccountRepository accountRepository;
    private final SegueRepository segueRepository;
    private final EventoService eventoService;
    private final FotoService fotoService;
    private final FotoRepository fotoRepository;
    private final PasswordEncoder passwordEncoder;
    private final GestoreSessione gestoreSessione;
    private final AvvisiService avvisi;
    private final IscrizioneService iscrizioneService;
    private final UsernameService usernameService;

    // ── Profili pubblici ──

    @Transactional(readOnly = true)
    public ProfiloResponse profilo(String username, Long chiHaChiesto) {
        Account account = trova(username);
        boolean sonoIo = chiHaChiesto != null && chiHaChiesto.equals(account.getId());
        Boolean campanella = chiHaChiesto == null || sonoIo ? null : segueRepository.campanella(chiHaChiesto, account.getId());
        Boolean loSeguo = chiHaChiesto == null || sonoIo ? null : campanella != null;
        return ProfiloResponse.da(account, segueRepository.contaSeguaci(account.getId()),
                segueRepository.contaSeguiti(account.getId()), loSeguo, sonoIo,
                segueRepository.contaEventi(account.getId()), segueRepository.categoriePrincipali(account.getId()),
                campanella);
    }

    @Transactional(readOnly = true)
    public List<SegueRepository.ProfiloBreve> seguaci(String username) {
        return segueRepository.seguaci(trova(username).getId());
    }

    @Transactional(readOnly = true)
    public List<SegueRepository.ProfiloBreve> seguiti(String username) {
        return segueRepository.seguiti(trova(username).getId());
    }

    @Transactional(readOnly = true)
    public Pagina<EventoResponse> passati(String username, int pagina) {
        return eventoService.passatiDi(trova(username).getId(), pagina);
    }

    @Transactional(readOnly = true)
    public Pagina<EventoResponse> eventi(String username, int pagina) {
        return eventoService.inProgrammaDi(List.of(trova(username).getId()), pagina);
    }

    // ── Segui ──

    @Transactional
    public void segui(long chi, String username) {
        Account seguito = trova(username);
        if (seguito.getId().equals(chi)) {
            throw ErroreApplicazione.datiNonValidi("SEGUI_TE_STESSO", "Non puoi seguire te stesso", null);
        }
        segueRepository.segui(chi, seguito.getId());
    }

    /** Accende o spegne la campanella di un profilo. Accenderla su un profilo che non segui lo fa anche seguire. */
    @Transactional
    public void campanella(long chi, String username, boolean accesa) {
        Account seguito = trova(username);
        if (seguito.getId().equals(chi)) {
            throw ErroreApplicazione.datiNonValidi("SEGUI_TE_STESSO", "Non puoi seguire te stesso", null);
        }
        if (accesa) {
            segueRepository.segui(chi, seguito.getId());
        }
        segueRepository.cambiaCampanella(chi, seguito.getId(), accesa);
    }

    @Transactional
    public void nonSeguire(long chi, String username) {
        segueRepository.nonSeguire(chi, trova(username).getId());
    }

    /** "Dai profili che segui": i prossimi eventi di chi seguo, per data. */
    @Transactional(readOnly = true)
    public Pagina<EventoResponse> eventiDeiSeguiti(long chi, int pagina) {
        return eventoService.inProgrammaDi(segueRepository.idSeguiti(chi), pagina);
    }

    // ── Il mio profilo ──

    @Transactional
    public MioAccountResponse modifica(long accountId, ProfiloRequest richiesta) {
        Account account = mio(accountId);
        boolean gestore = account.getRuolo() == Ruolo.ADMIN;
        String username = RegoleUsername.normalizza(richiesta.username());
        if (!username.equals(account.getUsername())) {
            RegoleUsername.controlla(username, gestore);
            if (usernameService.occupato(username, accountId)) {
                throw usernamePreso();
            }
            usernameService.lascia(accountId, account.getUsername(), username);
            account.setUsername(username);
        }
        if (!Objects.equals(richiesta.nome(), account.getNome())) {
            RegoleUsername.controllaNome(richiesta.nome(), gestore);
        }
        controllaLink(richiesta.link());
        account.setNome(richiesta.nome());
        account.setBio(richiesta.bio());
        account.setLink(richiesta.link());
        try {
            accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException e) {
            throw usernamePreso(); // qualcuno ha preso lo stesso username nello stesso istante
        }
        return MioAccountResponse.da(account);
    }

    @Transactional
    public MioAccountResponse cambiaFoto(long accountId, MultipartFile file) {
        Account account = mio(accountId);
        String vecchia = account.getFoto();
        account.setFoto(fotoService.salvaProfilo(file));
        if (vecchia != null) {
            fotoService.cancellaDopoCommit(List.of(vecchia));
        }
        return MioAccountResponse.da(account);
    }

    @Transactional
    public MioAccountResponse cambiaCopertina(long accountId, MultipartFile file) {
        Account account = mio(accountId);
        String vecchia = account.getCopertina();
        account.setCopertina(fotoService.salvaCopertina(file));
        if (vecchia != null) {
            fotoService.cancellaDopoCommit(List.of(vecchia));
        }
        return MioAccountResponse.da(account);
    }

    @Transactional
    public MioAccountResponse togliCopertina(long accountId) {
        Account account = mio(accountId);
        if (account.getCopertina() != null) {
            fotoService.cancellaDopoCommit(List.of(account.getCopertina()));
            account.setCopertina(null);
        }
        return MioAccountResponse.da(account);
    }

    /** Le scelte sugli avvisi email e su "chi ci va" (null = lascia com'è). */
    @Transactional
    public MioAccountResponse avvisi(long accountId, Boolean nuoviEventi, Boolean promemoria, Boolean riepilogo,
                                     Boolean mostraPartecipazioni) {
        Account account = mio(accountId);
        if (nuoviEventi != null) {
            account.setAvvisiNuoviEventi(nuoviEventi);
        }
        if (promemoria != null) {
            account.setAvvisiPromemoria(promemoria);
        }
        if (riepilogo != null) {
            account.setAvvisiRiepilogo(riepilogo);
        }
        if (mostraPartecipazioni != null) {
            account.setMostraPartecipazioni(mostraPartecipazioni);
        }
        return MioAccountResponse.da(account);
    }

    @Transactional
    public MioAccountResponse togliFoto(long accountId) {
        Account account = mio(accountId);
        if (account.getFoto() != null) {
            fotoService.cancellaDopoCommit(List.of(account.getFoto()));
            account.setFoto(null);
        }
        return MioAccountResponse.da(account);
    }

    /**
     * Elimina l'account (diritto alla cancellazione, GDPR): il database toglie in automatico eventi, foto,
     * "segui" e codici email; qui si pensa ai FILE (foto profilo e foto degli eventi) e alle sessioni,
     * ma solo dopo che il database ha confermato.
     */
    @Transactional
    public void elimina(long accountId, String password, String conferma) {
        Account account = mio(accountId);
        if (account.getPasswordHash() != null) {
            boolean giusta = password != null && password.getBytes(StandardCharsets.UTF_8).length <= 72
                    && passwordEncoder.matches(password, account.getPasswordHash());
            if (!giusta) {
                throw ErroreApplicazione.datiNonValidi("PASSWORD_ERRATA", "La password non è corretta", "password");
            }
        } else if (!"ELIMINA".equals(conferma)) {
            // Chi entra solo con Google non ha una password: deve scrivere la parola ELIMINA
            throw ErroreApplicazione.datiNonValidi("CONFERMA_ERRATA", "Per confermare scrivi ELIMINA", "conferma");
        }
        List<String> file = new ArrayList<>();
        if (account.getFoto() != null) {
            file.add(account.getFoto());
        }
        if (account.getCopertina() != null) {
            file.add(account.getCopertina());
        }
        for (Foto f : fotoRepository.findByOrganizzatore(accountId)) {
            file.add(f.getPercorso());
            file.add(f.getPercorsoMiniatura());
        }
        List<Long> postiLiberati = iscrizioneService.bloccaEventiDi(accountId);
        avvisi.organizzatoreSeNeVa(accountId); // prima di cancellare: dopo non si saprebbe più chi avvisare
        accountRepository.delete(account);
        accountRepository.flush();
        postiLiberati.forEach(iscrizioneService::promuovi); // chi era in lista d'attesa prende il posto
        fotoService.cancellaDopoCommit(file);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                gestoreSessione.chiudiTutte(accountId);
            }
        });
    }

    // ── Piccoli aiuti ──

    /**
     * Un profilo esiste (per gli altri) solo se la registrazione è completa e l'account non è sospeso.
     * Con uno username che ha cambiato si trova lo stesso: il vecchio link porta al profilo giusto.
     */
    private Account trova(String username) {
        return usernameService.diChiE(username).flatMap(accountRepository::findById)
                .filter(a -> a.isRegistrazioneCompletata() && !a.isSospeso())
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("PROFILO_NON_TROVATO", "Questo profilo non esiste"));
    }

    private Account mio(long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> ErroreApplicazione.nonAutenticato("SESSIONE_NON_VALIDA", "Devi accedere per continuare"));
    }

    private static ErroreApplicazione usernamePreso() {
        return ErroreApplicazione.conflitto("USERNAME_PRESO", "Questo username è già preso", "username");
    }

    private static void controllaLink(String link) {
        if (link == null) {
            return;
        }
        try {
            URI uri = new URI(link);
            if (("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null) {
                return;
            }
        } catch (URISyntaxException e) {
            // cade nell'errore qui sotto
        }
        throw ErroreApplicazione.datiNonValidi("LINK_NON_VALIDO",
                "Il link deve essere un indirizzo web che inizia con http:// o https://", "link");
    }
}
