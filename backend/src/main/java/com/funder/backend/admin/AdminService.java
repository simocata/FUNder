package com.funder.backend.admin;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.account.Ruolo;
import com.funder.backend.admin.dto.CategoriaAdminResponse;
import com.funder.backend.admin.dto.UtenteAdminResponse;
import com.funder.backend.avvisi.AvvisiService;
import com.funder.backend.categoria.Categoria;
import com.funder.backend.categoria.CategoriaRepository;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.comune.Pagina;
import com.funder.backend.sicurezza.GestoreSessione;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Gli strumenti dell'admin per utenti e categorie (per gli eventi c'è EventoService). */
@Service
@RequiredArgsConstructor
public class AdminService {

    private static final int DIMENSIONE_PAGINA = 20;

    private final AccountRepository accountRepository;
    private final CategoriaRepository categoriaRepository;
    private final GestoreSessione gestoreSessione;
    private final AvvisiService avvisi;

    // ── Utenti ──

    /** Elenco degli account, con ricerca facoltativa per username, nome o email. */
    @Transactional(readOnly = true)
    public Pagina<UtenteAdminResponse> utenti(String ricerca, int pagina) {
        var richiesta = PageRequest.of(Pagina.numero(pagina), DIMENSIONE_PAGINA, Sort.by("creatoIl").descending().and(Sort.by("id")));
        String testo = ricerca == null ? "" : ricerca.strip().toLowerCase(Locale.ROOT);
        var risultato = testo.isEmpty()
                ? accountRepository.findAll(richiesta)
                : accountRepository.cerca(testo.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"), richiesta);
        return Pagina.da(risultato, UtenteAdminResponse::da);
    }

    /**
     * Sospende o riattiva un account. Non si sospende se stessi né un altro admin. Sospendere chiude le sessioni.
     * I suoi eventi spariscono (o tornano): chi ci voleva andare riceve un avviso.
     */
    @Transactional
    public UtenteAdminResponse sospendi(long adminId, long accountId, boolean sospeso) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("UTENTE_NON_TROVATO", "Questo utente non esiste"));
        if (sospeso && (account.getId().equals(adminId) || account.getRuolo() == Ruolo.ADMIN)) {
            throw ErroreApplicazione.vietato("SOSPENSIONE_NON_CONSENTITA", "Non puoi sospendere un amministratore");
        }
        if (account.isSospeso() != sospeso) { // premere due volte non manda due avvisi
            avvisi.organizzatoreSospeso(accountId, sospeso);
        }
        account.setSospeso(sospeso);
        if (sospeso) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    gestoreSessione.chiudiTutte(accountId);
                }
            });
        }
        return UtenteAdminResponse.da(account);
    }

    @Transactional
    public UtenteAdminResponse verifica(long accountId, boolean verificato) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("UTENTE_NON_TROVATO", "Questo utente non esiste"));
        account.setVerificato(verificato);
        return UtenteAdminResponse.da(account);
    }

    // ── Categorie ──

    @Transactional(readOnly = true)
    public List<CategoriaAdminResponse> categorie() {
        return categoriaRepository.findAll(Sort.by("nome")).stream().map(CategoriaAdminResponse::da).toList();
    }

    @Transactional
    public CategoriaAdminResponse creaCategoria(String nome) {
        String slug = slug(nome);
        if (slug.length() < 2) {
            throw ErroreApplicazione.datiNonValidi("NOME_NON_VALIDO", "Usa un nome con almeno due lettere o numeri", "nome");
        }
        if (categoriaRepository.existsByNomeIgnoreCaseOrSlug(nome, slug)) {
            throw ErroreApplicazione.conflitto("CATEGORIA_ESISTENTE", "Esiste già una categoria con questo nome", "nome");
        }
        Categoria categoria = Categoria.nuova(nome, slug);
        try {
            return CategoriaAdminResponse.da(categoriaRepository.saveAndFlush(categoria));
        } catch (DataIntegrityViolationException e) {
            throw ErroreApplicazione.conflitto("CATEGORIA_ESISTENTE", "Esiste già una categoria con questo nome", "nome");
        }
    }

    /** Disattivata, una categoria non si può più scegliere; gli eventi che già la hanno la tengono. */
    @Transactional
    public CategoriaAdminResponse attivaCategoria(long id, boolean attiva) {
        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("CATEGORIA_NON_TROVATA", "Questa categoria non esiste"));
        categoria.setAttiva(attiva);
        return CategoriaAdminResponse.da(categoria);
    }

    /** "Cibo & Vino" diventa "cibo-vino": minuscolo, senza accenti, solo lettere, numeri e trattini. */
    static String slug(String nome) {
        String senzaAccenti = Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        String slug = senzaAccenti.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return slug.length() > 40 ? slug.substring(0, 40).replaceAll("-+$", "") : slug;
    }
}
