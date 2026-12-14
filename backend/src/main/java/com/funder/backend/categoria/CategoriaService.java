package com.funder.backend.categoria;

import com.funder.backend.categoria.dto.CategoriaResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;

    /** Le categorie che si possono scegliere (quelle disattivate non compaiono). */
    @Transactional(readOnly = true)
    public List<CategoriaResponse> elencoAttive() {
        return categoriaRepository.findByAttivaTrueOrderByNomeAsc().stream().map(CategoriaResponse::da).toList();
    }
}
