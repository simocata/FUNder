package com.funder.backend.categoria.dto;

import com.funder.backend.categoria.Categoria;

public record CategoriaResponse(Long id, String nome, String slug) {

    public static CategoriaResponse da(Categoria categoria) {
        return new CategoriaResponse(categoria.getId(), categoria.getNome(), categoria.getSlug());
    }
}
