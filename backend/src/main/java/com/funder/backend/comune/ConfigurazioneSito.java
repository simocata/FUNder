package com.funder.backend.comune;

import java.io.IOException;
import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Online il backend serve anche il sito React già costruito (npm run build), copiato in
 * src/main/resources/static dal Dockerfile. In sviluppo quella cartella è vuota e il sito lo serve Vite:
 * qui allora non succede niente.
 *
 * <ul>
 *   <li>/assets/...: i file di Vite hanno l'impronta nel nome (es. index-a1b2c3.js), non cambiano mai:
 *       il browser li tiene un anno;</li>
 *   <li>qualsiasi altro indirizzo che non è un file (/eventi/12, /@mario, ...) riceve index.html,
 *       e poi è React Router a mostrare la pagina giusta. index.html non va mai tenuto in memoria,
 *       altrimenti dopo un aggiornamento il browser cercherebbe file che non esistono più.</li>
 * </ul>
 * I controller (/api/...) e le foto (/media/...) hanno la precedenza su queste regole.
 */
@Configuration
class ConfigurazioneSito implements WebMvcConfigurer {

    private static final String CARTELLA = "classpath:/static/";
    private static final ClassPathResource INDICE = new ClassPathResource("static/index.html");

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registro) {
        if (!INDICE.exists()) {
            return; // sviluppo: il sito lo serve Vite
        }
        registro.addResourceHandler("/assets/**")
                .addResourceLocations(CARTELLA + "assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        registro.addResourceHandler("/**")
                .addResourceLocations(CARTELLA)
                .setCacheControl(CacheControl.noCache())
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String percorso, Resource cartella) throws IOException {
                        Resource file = cartella.createRelative(percorso);
                        if (file.exists() && file.isReadable()) {
                            return file;
                        }
                        // Un indirizzo sbagliato delle API o un file mancante resta un 404, non la pagina del sito
                        boolean pagina = !percorso.startsWith("api/") && !percorso.startsWith("actuator")
                                && !percorso.startsWith("assets/") && !percorso.startsWith("media/");
                        return pagina ? INDICE : null;
                    }
                });
    }
}
