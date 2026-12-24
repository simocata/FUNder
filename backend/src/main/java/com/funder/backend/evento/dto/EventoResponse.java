package com.funder.backend.evento.dto;

import com.funder.backend.categoria.Categoria;
import com.funder.backend.categoria.dto.CategoriaResponse;
import com.funder.backend.evento.Evento;
import com.funder.backend.foto.dto.FotoResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** L'evento come lo vede il sito: l'entità non esce mai dal backend. */
public record EventoResponse(
        Long id,
        String titolo,
        String descrizione,
        Instant inizio,
        Instant fine,
        Instant termine, // quando è finito: la fine, o 6 ore dopo l'inizio se manca
        String luogo,
        String indirizzo,
        double latitudine,
        double longitudine,
        BigDecimal prezzo,
        String linkEsterno,
        boolean visibile,
        boolean postiLimitati,
        boolean chiediPartecipazione,
        boolean iscrizioniAperte,
        Integer postiMassimi,
        long cuori,
        long visite,
        long ciVanno,
        long postiOccupati,
        List<CategoriaResponse> categorie,
        List<FotoResponse> foto,
        OrganizzatoreResponse organizzatore,
        Instant creatoIl,
        Double distanzaKm) { // solo quando si cerca per posizione, altrimenti null

    public static EventoResponse da(Evento evento) {
        return da(evento, null);
    }

    public static EventoResponse da(Evento evento, Double distanzaKm) {
        List<CategoriaResponse> categorie = evento.getCategorie().stream()
                .sorted(Comparator.comparing(Categoria::getNome))
                .map(CategoriaResponse::da)
                .toList();
        return new EventoResponse(evento.getId(), evento.getTitolo(), evento.getDescrizione(), evento.getInizio(),
                evento.getFine(), evento.getTermine(), evento.getLuogo(), evento.getIndirizzo(), evento.getLatitudine(),
                evento.getLongitudine(), evento.getPrezzo(), evento.getLinkEsterno(), evento.isVisibile(),
                evento.isPostiLimitati(), evento.isChiediPartecipazione(), evento.isIscrizioniAperte(), evento.getPostiMassimi(), evento.getCuori(), evento.getVisite(),
                evento.getCiVanno(), evento.getPostiOccupati(),
                categorie, evento.getFoto().stream().map(FotoResponse::da).toList(), OrganizzatoreResponse.da(evento.getOrganizzatore()), evento.getCreatoIl(),
                distanzaKm == null ? null : Math.round(distanzaKm * 10) / 10.0);
    }
}
