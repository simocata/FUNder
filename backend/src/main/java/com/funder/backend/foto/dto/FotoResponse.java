package com.funder.backend.foto.dto;

import com.funder.backend.foto.Foto;

/** Gli indirizzi (già completi, da usare così come sono) della foto grande e della miniatura. */
public record FotoResponse(Long id, String url, String miniatura) {

    public static FotoResponse da(Foto foto) {
        return new FotoResponse(foto.getId(), "/media/" + foto.getPercorso(), "/media/" + foto.getPercorsoMiniatura());
    }
}
