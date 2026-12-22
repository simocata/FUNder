package com.funder.backend.evento;

import com.funder.backend.foto.dto.FotoResponse;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * Il link da condividere (WhatsApp, Telegram...): una paginetta con titolo, descrizione e foto dell'evento
 * (che i programmi di chat leggono per fare l'anteprima) e poi manda subito alla pagina vera del sito.
 * Serve perché il sito è fatto con JavaScript e quei programmi non lo eseguono.
 */
@RestController
@RequiredArgsConstructor
public class CondividiController {

    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("EEEE d MMMM 'alle' HH:mm", Locale.ITALIAN)
            .withZone(ZoneId.of("Europe/Rome"));

    private final EventoRepository eventoRepository;

    @Value("${funder.sito.indirizzo}")
    private String indirizzoSito;

    @GetMapping(value = "/condividi/{id}", produces = MediaType.TEXT_HTML_VALUE)
    @Transactional(readOnly = true)
    public ResponseEntity<String> condividi(@PathVariable long id) {
        Evento evento = eventoRepository.findWithOrganizzatoreById(id)
                .filter(e -> e.isVisibile() && !e.getOrganizzatore().isSospeso()).orElse(null);
        if (evento == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.TEXT_HTML)
                    .body("<!doctype html><meta charset=\"utf-8\"><title>FUNder</title><p>Questo evento non esiste.</p>");
        }
        String pagina = indirizzoSito + "/eventi/" + evento.getId();
        String titolo = evento.getTitolo() + " · FUNder";
        String prezzo = evento.getPrezzo().signum() == 0 ? "gratis" : evento.getPrezzo().toPlainString() + " €";
        String descrizione = QUANDO.format(evento.getInizio()) + " · " + evento.getLuogo() + " · " + prezzo;
        String foto = evento.getFoto().stream().findFirst().map(FotoResponse::da).map(FotoResponse::url).orElse(null);
        StringBuilder html = new StringBuilder("<!doctype html><html lang=\"it\"><head><meta charset=\"utf-8\">");
        html.append("<title>").append(HtmlUtils.htmlEscape(titolo)).append("</title>");
        meta(html, "og:type", "website");
        meta(html, "og:site_name", "FUNder");
        meta(html, "og:title", evento.getTitolo());
        meta(html, "og:description", descrizione);
        meta(html, "og:url", pagina);
        if (foto != null) {
            meta(html, "og:image", foto.startsWith("http") ? foto : indirizzoSito + foto);
            html.append("<meta name=\"twitter:card\" content=\"summary_large_image\">");
        }
        html.append("<meta http-equiv=\"refresh\" content=\"0; url=").append(HtmlUtils.htmlEscape(pagina)).append("\">");
        html.append("</head><body><p><a href=\"").append(HtmlUtils.htmlEscape(pagina)).append("\">")
                .append(HtmlUtils.htmlEscape(evento.getTitolo())).append("</a></p></body></html>");
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html.toString());
    }

    private static void meta(StringBuilder html, String nome, String valore) {
        html.append("<meta property=\"").append(nome).append("\" content=\"").append(HtmlUtils.htmlEscape(valore)).append("\">");
    }
}
