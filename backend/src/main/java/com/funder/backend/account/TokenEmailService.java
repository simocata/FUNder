package com.funder.backend.account;

import com.funder.backend.comune.ErroreApplicazione;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le "chiavi usa e getta" dei link via email (architettura, sezione 3):
 * 1. si genera un codice casuale lunghissimo e se ne salva solo l'impronta (SHA-256);
 * 2. il codice vero va nel link dell'email;
 * 3. al clic si controlla che esista e non sia scaduto, poi si cancella.
 */
@Service
@RequiredArgsConstructor
class TokenEmailService {

    private static final SecureRandom CASUALE = new SecureRandom();

    private final TokenEmailRepository tokenRepository;
    private final Clock orologio;

    /** Crea un nuovo link e restituisce il codice vero (da mettere nell'email, mai salvato). */
    @Transactional
    String crea(Account account, TipoToken tipo) {
        return crea(account, tipo, null);
    }

    /** Come sopra; nuovaEmail serve solo a CAMBIO_EMAIL. */
    @Transactional
    String crea(Account account, TipoToken tipo, String nuovaEmail) {
        tokenRepository.cancellaTutti(account, tipo);
        byte[] byteCasuali = new byte[32];
        CASUALE.nextBytes(byteCasuali);
        String codice = Base64.getUrlEncoder().withoutPadding().encodeToString(byteCasuali);
        tokenRepository.save(new TokenEmail(account, impronta(codice), tipo, nuovaEmail, orologio.instant()));
        return codice;
    }

    /** Controlla il codice ricevuto dal link, lo cancella e restituisce l'account a cui appartiene. */
    @Transactional(noRollbackFor = ErroreApplicazione.class)
    Account usa(String codice, TipoToken tipo) {
        return consuma(codice, tipo).getAccount();
    }

    /** Come {@link #usa}, ma restituisce tutto il link (per CAMBIO_EMAIL serve anche il nuovo indirizzo). */
    @Transactional(noRollbackFor = ErroreApplicazione.class)
    TokenEmail consuma(String codice, TipoToken tipo) {
        TokenEmail token = tokenRepository.findByHashTokenAndTipo(impronta(codice), tipo)
                .orElseThrow(() -> ErroreApplicazione.datiNonValidi("LINK_NON_VALIDO",
                        "Il link non è valido o è già stato usato", null));
        if (tokenRepository.cancellaPerId(token.getId()) == 0) {
            throw ErroreApplicazione.datiNonValidi("LINK_NON_VALIDO",
                    "Il link non è valido o è già stato usato", null);
        }
        if (token.scaduto(orologio.instant())) {
            throw ErroreApplicazione.datiNonValidi("LINK_SCADUTO", "Il link è scaduto: richiedine uno nuovo", null);
        }
        return token;
    }

    /** Annulla i link di quel tipo non ancora aperti. */
    @Transactional
    void annulla(Account account, TipoToken... tipi) {
        for (TipoToken tipo : tipi) {
            tokenRepository.cancellaTutti(account, tipo);
        }
    }

    /** Quando è stato mandato l'ultimo link di quel tipo a quell'account (se ce n'è uno ancora valido). */
    @Transactional(readOnly = true)
    Optional<Instant> ultimoInvio(Account account, TipoToken tipo) {
        return tokenRepository.findFirstByAccountAndTipoOrderByCreatoIlDesc(account, tipo).map(TokenEmail::getCreatoIl);
    }

    /** Pulizia: un link scaduto non serve più. Un minuto dopo l'avvio e poi ogni sei ore. */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT6H")
    @Transactional
    public void cancellaScaduti() {
        tokenRepository.cancellaScaduti(orologio.instant());
    }

    private static String impronta(String codice) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(codice.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 non disponibile", e);
        }
    }
}
