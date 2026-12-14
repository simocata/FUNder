package com.funder.backend.foto;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FotoRepository extends JpaRepository<Foto, Long> {

    /** Tutte le foto degli eventi di una persona (per cancellarne i file quando elimina l'account). */
    @Query("select f from Foto f where f.evento.organizzatore.id = :accountId")
    List<Foto> findByOrganizzatore(Long accountId);
}
