package com.funder.backend.categoria;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    List<Categoria> findByAttivaTrueOrderByNomeAsc();

    List<Categoria> findByIdInAndAttivaTrue(Collection<Long> ids);
}
