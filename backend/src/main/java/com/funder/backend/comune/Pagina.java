package com.funder.backend.comune;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Una pagina di risultati (20 alla volta): il formato unico per tutti gli elenchi. */
public record Pagina<T>(List<T> contenuto, int pagina, int dimensione, long totaleElementi, int totalePagine) {

    public static <E, T> Pagina<T> da(Page<E> pagina, Function<E, T> conversione) {
        return new Pagina<>(pagina.getContent().stream().map(conversione).toList(), pagina.getNumber(),
                pagina.getSize(), pagina.getTotalElements(), pagina.getTotalPages());
    }
}
