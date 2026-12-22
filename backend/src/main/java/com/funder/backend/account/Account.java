package com.funder.backend.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un account di FUNder (tabella "account", creata da Flyway in V2__account.sql).
 *
 * <p>Questa classe NON esce mai dal backend: verso il sito si mandano solo DTO
 * con i campi che chi guarda può vedere (email e data di nascita restano private).
 */
@Entity
@Table(name = "account")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // serve a Hibernate, non a noi
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ── Dati privati ──
    @Column(nullable = false)
    private String email;

    private String passwordHash;

    private LocalDate dataNascita;

    // ── Profilo pubblico ──
    private String username;
    private String nome;
    private String foto;
    private String bio;
    private String link;

    // ── Stato ──
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Ruolo ruolo = Ruolo.UTENTE;

    private boolean emailVerificata;
    private boolean sospeso;
    /** Organizzatore verificato dall'admin (la spunta accanto al nome). */
    private boolean verificato;

    // Avvisi per email (la campanella sul sito c'è sempre) e privacy di "chi ci va"
    private boolean avvisiNuoviEventi = true;
    private boolean avvisiPromemoria = true;
    private boolean avvisiRiepilogo = true;
    private boolean mostraPartecipazioni;
    private String copertina;
    private boolean registrazioneCompletata;

    /**
     * Sale quando tutte le sessioni dell'account vengono chiuse (vedi GestoreSessione.chiudiTutte).
     * Lo scrive solo il database: Hibernate non lo sovrascrive mai con un valore vecchio.
     */
    @Column(insertable = false, updatable = false)
    private int versioneSessione;
    private Instant terminiAccettatiIl;

    @Column(nullable = false, updatable = false)
    private Instant creatoIl = Instant.now();

    public void completaRegistrazione(String username, LocalDate dataNascita) {
        this.username = username;
        this.dataNascita = dataNascita;
        this.terminiAccettatiIl = Instant.now();
        this.registrazioneCompletata = true;
    }

    /** Il nome del permesso usato dalla sessione: chi non ha finito la registrazione ha solo il permesso INCOMPLETO. */
    public String permesso() {
        return registrazioneCompletata ? ruolo.name() : "INCOMPLETO";
    }

    /** Primo accesso con Google: email già verificata da Google, mancano username, data di nascita e termini. */
    public static Account daGoogle(String email, String nome) {
        Account account = new Account();
        account.email = email;
        account.nome = nome;
        account.emailVerificata = true;
        return account;
    }

    /** Un nuovo account registrato con email e password (registrazione classica). */
    public static Account nuovo(String email, String passwordHash, String username, LocalDate dataNascita) {
        Account account = new Account();
        account.email = email;
        account.passwordHash = passwordHash;
        account.username = username;
        account.dataNascita = dataNascita;
        account.terminiAccettatiIl = Instant.now();
        account.registrazioneCompletata = true;
        return account;
    }
}
