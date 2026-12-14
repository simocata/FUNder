package com.funder.backend.admin.dto;

import com.funder.backend.categoria.Categoria;

public record CategoriaAdminResponse(Long id, String nome, String slug, boolean attiva) {

    public static CategoriaAdminResponse da(Categoria c) {
        return new CategoriaAdminResponse(c.getId(), c.getNome(), c.getSlug(), c.isAttiva());
    }
}
