package com.funder.backend.categoria;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Una categoria (Musica, Sport, ...). Non si cancella: si disattiva. */
@Entity
@Table(name = "categoria")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;
    private String slug;
    private boolean attiva = true;

    public static Categoria nuova(String nome, String slug) {
        Categoria categoria = new Categoria();
        categoria.nome = nome;
        categoria.slug = slug;
        return categoria;
    }
}
