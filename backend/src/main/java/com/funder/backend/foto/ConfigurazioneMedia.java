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
                .addResourceLocations(archivio.base().toUri().toString())
                // I nomi sono casuali e i file non cambiano mai: il browser può tenerli in memoria
                .setCachePeriod(60 * 60 * 24 * 30);
    }
}
