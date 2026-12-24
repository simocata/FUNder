package com.funder.backend.evento;

import com.funder.backend.account.Account;
import com.funder.backend.categoria.Categoria;
import com.funder.backend.foto.Foto;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.Formula;

/**
 * Un evento (tabella "evento", V4__categorie_ed_eventi.sql). Come per Account,
 * la classe non esce dal backend: verso il sito si usano i DTO.
 */
@Entity
@Table(name = "evento")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizzatore_id", updatable = false)
    private Account organizzatore;

    private String titolo;
    private String descrizione;
    private Instant inizio;
    private Instant fine;
    // Quando è finito davvero: la calcola il database (V21), qui serve solo per le ricerche
    @Column(insertable = false, updatable = false)
    private Instant termine;
    private String luogo;
    private String indirizzo;
    private double latitudine;
    private double longitudine;

    @Column(nullable = false)
    private BigDecimal prezzo = BigDecimal.ZERO;

    private String linkEsterno;
    private boolean visibile = true;
    private boolean postiLimitati;
    private boolean chiediPartecipazione;
    private boolean iscrizioniAperte;
    private Integer postiMassimi; // vuoto = posti illimitati

    // Le visite le aumenta solo il database (vedi EventoRepository.contaVisita): salvando l'evento non si toccano
    @Column(insertable = false, updatable = false)
    private long visite;

    // Quante persone hanno messo il cuore: si conta mentre si legge l'evento
    @Formula("(select count(*) from preferito p where p.evento_id = id)")
    private long cuori;

    /** Chi ci va: "Ci vado" del sondaggio + persone iscritte (senza la lista d'attesa). */
    @Formula("""
            ((select count(*) from partecipazione p where p.evento_id = id and p.risposta = 'SI')
             + (select coalesce(sum(i.persone), 0) from iscrizione i where i.evento_id = id and not i.in_attesa))""")
    private long ciVanno;

    /** I posti già presi dagli iscritti (per "Ultimi posti" ed "Esaurito"). */
    @Formula("(select coalesce(sum(i.persone), 0) from iscrizione i where i.evento_id = id and not i.in_attesa)")
    private long postiOccupati;

    @Column(nullable = false, updatable = false)
    private Instant creatoIl = Instant.now();

    @Column(nullable = false)
    private Instant modificatoIl = Instant.now();

    // OrderBy: la prima foto (posizione 0) è quella di copertina
    @OneToMany(mappedBy = "evento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("posizione")
    @BatchSize(size = 50)
    private List<Foto> foto = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "evento_categoria",
            joinColumns = @JoinColumn(name = "evento_id"),
            inverseJoinColumns = @JoinColumn(name = "categoria_id"))
    @BatchSize(size = 50)
    private Set<Categoria> categorie = new LinkedHashSet<>();

    /** Un evento senza ora di fine si considera "ancora in corso" per queste ore dopo l'inizio (come in V21). */
    public static final Duration DURATA_PRESUNTA = Duration.ofHours(6);

    /** L'unica regola per dire quando finisce un evento. Calcolata qui perché sia giusta anche prima di salvare. */
    public Instant getTermine() {
        return termine(inizio, fine);
    }

    public static Instant termine(Instant inizio, Instant fine) {
        return fine != null ? fine : inizio.plus(DURATA_PRESUNTA);
    }

    public Evento(Account organizzatore) {
        this.organizzatore = organizzatore;
    }
}
