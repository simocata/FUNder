package com.funder.backend.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Un link usa e getta mandato per email (tabella token_email). Nel database c'è solo l'impronta. */
@Entity
@Table(name = "token_email")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class TokenEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @Column(nullable = false)
    private String hashToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoToken tipo;

    /** Solo per CAMBIO_EMAIL: l'indirizzo che diventerà quello dell'account quando si apre il link. */
    @Column(updatable = false)
    private String nuovaEmail;

    @Column(nullable = false)
    private Instant scadeIl;

    @Column(nullable = false, updatable = false)
    private Instant creatoIl;

    TokenEmail(Account account, String hashToken, TipoToken tipo, String nuovaEmail, Instant adesso) {
        this.nuovaEmail = nuovaEmail;
        this.account = account;
        this.hashToken = hashToken;
        this.tipo = tipo;
        this.creatoIl = adesso;
        this.scadeIl = adesso.plus(tipo.durata());
    }

    boolean scaduto(Instant adesso) {
        return !adesso.isBefore(scadeIl);
    }
}
