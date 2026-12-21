package com.funder.backend.foto;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Serve i file della cartella dei media all'indirizzo /media/... (le foto sono pubbliche). */
@Configuration
@RequiredArgsConstructor
class ConfigurazioneMedia implements WebMvcConfigurer {

    private final ArchivioDisco archivio;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registro) {
        registro.addResourceHandler("/media/**")
                .addResourceLocations(indirizzoCartella())
                // I nomi sono casuali e i file non cambiano mai: il browser può tenerli in memoria
                .setCachePeriod(60 * 60 * 24 * 30);
    }

    /**
     * L'indirizzo della cartella DEVE finire con "/". Java lo aggiunge solo se la cartella esiste già:
     * al primissimo avvio non c'è, e senza la barra le foto darebbero 404 fino al riavvio.
     */
    private String indirizzoCartella() {
        String indirizzo = archivio.base().toUri().toString();
        return indirizzo.endsWith("/") ? indirizzo : indirizzo + "/";
    }
}
