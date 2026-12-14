package com.funder.backend.categoria;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    List<Categoria> findByAttivaTrueOrderByNomeAsc();

    boolean existsByNomeIgnoreCaseOrSlug(String nome, String slug);

    List<Categoria> findByIdInAndAttivaTrue(Collection<Long> ids);
}
