package com.funder.backend.foto;

import com.funder.backend.evento.Evento;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Una foto di un evento: nel database solo i percorsi dei due file (grande e miniatura). */
@Entity
@Table(name = "foto")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Foto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evento_id", updatable = false)
    private Evento evento;

    private String percorso;
    private String percorsoMiniatura;
    @JdbcTypeCode(SqlTypes.SMALLINT) // nel database è uno smallint (V5)
    private int posizione;

    public Foto(Evento evento, String percorso, String percorsoMiniatura, int posizione) {
        this.evento = evento;
        this.percorso = percorso;
        this.percorsoMiniatura = percorsoMiniatura;
        this.posizione = posizione;
    }
}
