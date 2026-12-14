package com.funder.backend.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.foto.ArchivioDisco;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/**
 * Le foto degli eventi, con il disco vero (cartella target/media-test).
 * NON è una classe @Transactional: i file si cancellano "dopo il commit", quindi qui serve il database vero
 * (e a fine test si ripulisce a mano).
 */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class FotoTest {

    private static final String EMAIL = "foto@funder.test";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired ArchivioDisco archivio;

    Account mario;
    Long musica;

    @BeforeEach
    void prepara() {
        pulisci();
        Account a = Account.nuovo(EMAIL, "hash", "foto.test", LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        mario = accountRepository.saveAndFlush(a);
        musica = jdbc.queryForObject("select id from categoria where slug = 'musica'", Long.class);
    }

    @AfterEach
    void pulisci() {
        accountRepository.findByEmail(EMAIL).ifPresent(a -> {
            // Prima i file sul disco (il database da solo non sa cancellarli), poi gli eventi
            jdbc.queryForList("select f.percorso, f.percorso_miniatura from foto f join evento e on e.id = f.evento_id "
                    + "where e.organizzatore_id = ?", a.getId())
                    .forEach(riga -> riga.values().forEach(p -> archivio.cancella(p.toString())));
            jdbc.update("delete from evento where organizzatore_id = ?", a.getId());
            jdbc.update("delete from spring_session where principal_name = ?", String.valueOf(a.getId()));
            accountRepository.delete(a);
        });
    }

    private Map<String, Object> corpo() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("titolo", "Con foto");
        m.put("inizio", Instant.now().plus(2, ChronoUnit.DAYS).toString());
        m.put("luogo", "Pub");
        m.put("indirizzo", "Via Roma 1, Milano");
        m.put("latitudine", 45.0);
        m.put("longitudine", 9.0);
        m.put("prezzo", 0);
        m.put("categorie", List.of(musica));
        return m;
    }

    private MockMultipartHttpServletRequestBuilder richiesta(HttpMethod metodo, String url, MockMultipartFile... foto)
            throws Exception {
        MockMultipartHttpServletRequestBuilder b = multipart(metodo, url)
                .file(new MockMultipartFile("evento", "", "application/json", json.writeValueAsBytes(corpo())));
        for (MockMultipartFile f : foto) {
            b.file(f);
        }
        b.with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf());
        return b;
    }

    private static MockMultipartFile foto(String nome, String tipo, byte[] contenuto) {
        return new MockMultipartFile("foto", nome, tipo, contenuto);
    }

    private JsonNode pubblica(MockMultipartFile... f) throws Exception {
        return json.readTree(mvc.perform(richiesta(HttpMethod.POST, "/api/eventi", f)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private Path file(String url) {
        return archivio.base().resolve(url.substring("/media/".length()));
    }

    @Test
    void leFotoVengonoRidimensionateRinominateESenzaDatiNascosti() throws Exception {
        JsonNode evento = pubblica(foto("IMG_1234 mia casa.PNG", "image/png", FotoDiProvaPubblica.png(3200, 2400)),
                foto("b.jpg", "image/jpeg", FotoDiProvaPubblica.jpeg(500, 300)));

        JsonNode fotoRisposta = evento.get("foto");
        assertThat(fotoRisposta).hasSize(2);
        String url = fotoRisposta.get(0).get("url").asText();
        String mini = fotoRisposta.get(0).get("miniatura").asText();
        assertThat(url).startsWith("/media/eventi/").endsWith(".jpg").doesNotContain("IMG_1234").doesNotContain("mia casa");

        BufferedImage grande = ImageIO.read(file(url).toFile());
        BufferedImage piccola = ImageIO.read(file(mini).toFile());
        assertThat(Math.max(grande.getWidth(), grande.getHeight())).isEqualTo(1600); // 3200x2400 -> 1600x1200
        assertThat(grande.getHeight()).isEqualTo(1200);
        assertThat(Math.max(piccola.getWidth(), piccola.getHeight())).isEqualTo(400);
        // Una foto piccola non si ingrandisce
        BufferedImage seconda = ImageIO.read(file(fotoRisposta.get(1).get("url").asText()).toFile());
        assertThat(seconda.getWidth()).isEqualTo(500);
        // Il file è davvero un JPEG (inizia con FF D8) e il database ha i percorsi
        assertThat(Files.readAllBytes(file(url))[0] & 0xFF).isEqualTo(0xFF);
        assertThat(jdbc.queryForObject("select count(*) from foto where evento_id = ?", Integer.class,
                evento.get("id").asLong())).isEqualTo(2);
    }

    @Test
    void leFotoSiVedonoDaTuttiSenzaLogin() throws Exception {
        JsonNode evento = pubblica(foto("a.png", "image/png", FotoDiProvaPubblica.png(300, 300)));
        String url = evento.get("foto").get(0).get("url").asText();
        mvc.perform(get(url)).andExpect(status().isOk());
        mvc.perform(get("/media/eventi/non-esiste.jpg")).andExpect(status().isNotFound());
        mvc.perform(get("/media/../application.properties")).andExpect(status().is4xxClientError());
    }

    @Test
    void ilLettoreDiWebPCe() {
        // Senza la libreria imageio-webp le foto WebP degli smartphone verrebbero rifiutate
        assertThat(ImageIO.getImageReadersByFormatName("webp").hasNext()).isTrue();
    }

    @Test
    void soloImmaginiVere() throws Exception {
        byte[] testo = "non sono una foto".repeat(10).getBytes(StandardCharsets.UTF_8);
        // Un file di testo con nome e tipo da foto
        mvc.perform(richiesta(HttpMethod.POST, "/api/eventi", foto("finta.jpg", "image/jpeg", testo)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FOTO_NON_VALIDA"));
        // Un PNG troncato (intestazione giusta, resto rotto)
        byte[] png = FotoDiProvaPubblica.png(100, 100);
        byte[] rotto = java.util.Arrays.copyOf(png, 40);
        mvc.perform(richiesta(HttpMethod.POST, "/api/eventi", foto("rotta.png", "image/png", rotto)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FOTO_NON_VALIDA"));
        // Nulla è stato salvato
        assertThat(jdbc.queryForObject("select count(*) from evento where organizzatore_id = ?", Integer.class, mario.getId()))
                .isZero();
    }

    @Test
    void daUnaATreFoto() throws Exception {
        mvc.perform(richiesta(HttpMethod.POST, "/api/eventi"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FOTO_MANCANTI"));
        MockMultipartFile f = foto("a.png", "image/png", FotoDiProvaPubblica.png(100, 100));
        mvc.perform(richiesta(HttpMethod.POST, "/api/eventi", f, f, f, f))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("TROPPE_FOTO"));
        pubblica(f, f, f); // tre vanno bene
    }

    @Test
    void unaFotoTroppoPesanteDa413() throws Exception {
        byte[] grossa = new byte[6 * 1024 * 1024];
        mvc.perform(richiesta(HttpMethod.POST, "/api/eventi", foto("grossa.png", "image/png", grossa)))
                .andExpect(status().is4xxClientError()).andExpect(jsonPath("$.codice").value("FOTO_TROPPO_GRANDE"));
    }

    @Test
    void inModificaSiTengonoSiTolgonoESiAggiungonoLeFoto() throws Exception {
        JsonNode evento = pubblica(foto("a.png", "image/png", FotoDiProvaPubblica.png(300, 300)),
                foto("b.png", "image/png", FotoDiProvaPubblica.png(310, 300)));
        long id = evento.get("id").asLong();
        long prima = evento.get("foto").get(0).get("id").asLong();
        Path fileDellaSeconda = file(evento.get("foto").get(1).get("url").asText());
        Path fileMiniDellaSeconda = file(evento.get("foto").get(1).get("miniatura").asText());
        assertThat(fileDellaSeconda).exists();

        // Tengo la prima, tolgo la seconda, ne aggiungo una nuova
        JsonNode dopo = json.readTree(mvc.perform(
                        richiesta(HttpMethod.PUT, "/api/eventi/" + id, foto("c.png", "image/png", FotoDiProvaPubblica.png(320, 300)))
                                .param("tieniFoto", String.valueOf(prima)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(dopo.get("foto")).hasSize(2);
        assertThat(dopo.get("foto").get(0).get("id").asLong()).isEqualTo(prima);
        assertThat(fileDellaSeconda).doesNotExist();
        assertThat(fileMiniDellaSeconda).doesNotExist();

        // Una foto che non è di questo evento non si può "tenere"
        mvc.perform(richiesta(HttpMethod.PUT, "/api/eventi/" + id).param("tieniFoto", "999999999"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FOTO_NON_VALIDA"));
        // Senza tenere né aggiungere nulla resterebbe senza foto
        mvc.perform(richiesta(HttpMethod.PUT, "/api/eventi/" + id))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FOTO_MANCANTI"));
        // ... e la prima foto è ancora lì
        assertThat(file(evento.get("foto").get(0).get("url").asText())).exists();
    }

    @Test
    void cancellandoLEventoSiCancellanoIFile() throws Exception {
        JsonNode evento = pubblica(foto("a.png", "image/png", FotoDiProvaPubblica.png(300, 300)));
        Path grande = file(evento.get("foto").get(0).get("url").asText());
        Path mini = file(evento.get("foto").get(0).get("miniatura").asText());
        assertThat(grande).exists();
        assertThat(mini).exists();

        mvc.perform(delete("/api/eventi/" + evento.get("id").asLong()).with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(grande).doesNotExist();
        assertThat(mini).doesNotExist();
        assertThat(jdbc.queryForObject("select count(*) from foto", Integer.class)).isZero();
    }

    @Test
    void seIlDatabaseRifiutaTuttoNonRestanoFileOrfani() throws Exception {
        long prima = contaFile();
        // Foto valida ma dati sbagliati (categoria inesistente): il service lancia dopo aver controllato, ma prima di salvare
        Map<String, Object> male = corpo();
        male.put("categorie", List.of(999_999));
        mvc.perform(multipart("/api/eventi")
                        .file(new MockMultipartFile("evento", "", "application/json", json.writeValueAsBytes(male)))
                        .file(foto("a.png", "image/png", FotoDiProvaPubblica.png(200, 200)))
                        .with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isBadRequest());
        assertThat(contaFile()).isEqualTo(prima);
    }

    private long contaFile() throws Exception {
        Path cartella = archivio.base().resolve("eventi");
        if (!Files.exists(cartella)) {
            return 0;
        }
        try (var s = Files.list(cartella)) {
            return s.count();
        }
    }
}
