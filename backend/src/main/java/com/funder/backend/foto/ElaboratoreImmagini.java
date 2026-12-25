package com.funder.backend.foto;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.funder.backend.comune.ErroreApplicazione;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Iterator;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.stereotype.Component;

/**
 * Controlla e rielabora le foto ricevute:
 * <ol>
 *   <li>il tipo vero (JPEG, PNG, WebP) si legge dal CONTENUTO, non dal nome del file;</li>
 *   <li>niente "bombe" (immagini enormi che riempiono la memoria);</li>
 *   <li>si ridisegna l'immagine da zero: così spariscono i dati EXIF (GPS compreso) e ogni altro contenuto nascosto;</li>
 *   <li>si producono due JPEG: grande (max 1600 px) e miniatura (max 400 px).</li>
 * </ol>
 */
@Component
public class ElaboratoreImmagini {

    static final int LATO_GRANDE = 1600;
    static final int LATO_MINIATURA = 400;
    /**
     * Oltre questi pixel (es. 6000 x 4000 = 24 milioni) rifiutiamo l'immagine senza nemmeno aprirla:
     * aperta in memoria ogni pixel pesa 4 byte, quindi al massimo circa 100 MB.
     * I telefoni fanno foto anche più grandi: le rimpicciolisce il sito prima di inviarle (vedi riduciFoto.js).
     */
    static final long MAX_PIXEL = 25_000_000L;

    /**
     * Quante foto si elaborano nello stesso momento. Ognuna può occupare 100 MB di memoria e un processore:
     * senza questo freno pochi caricamenti insieme farebbero cadere un server piccolo.
     * Chi arriva quando sono tutti occupati aspetta il suo turno (al massimo ATTESA_MASSIMA).
     */
    static final int ELABORAZIONI_INSIEME = 2;
    static final Duration ATTESA_MASSIMA = Duration.ofSeconds(20);

    private final Semaphore turni = new Semaphore(ELABORAZIONI_INSIEME, true);

    public record Risultato(byte[] grande, byte[] miniatura) {
    }

    public Risultato elabora(byte[] contenuto) {
        if (!tipoRiconosciuto(contenuto)) {
            throw nonValida();
        }
        try {
            if (!turni.tryAcquire(ATTESA_MASSIMA.toMillis(), TimeUnit.MILLISECONDS)) {
                throw occupato();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw occupato();
        }
        try {
            return elaboraAlMioTurno(contenuto);
        } finally {
            turni.release();
        }
    }

    private Risultato elaboraAlMioTurno(byte[] contenuto) {
        try (ImageInputStream flusso = ImageIO.createImageInputStream(new ByteArrayInputStream(contenuto))) {
            Iterator<ImageReader> lettori = ImageIO.getImageReaders(flusso);
            if (!lettori.hasNext()) {
                throw nonValida();
            }
            ImageReader lettore = lettori.next();
            try {
                lettore.setInput(flusso, true, true);
                if ((long) lettore.getWidth(0) * lettore.getHeight(0) > MAX_PIXEL) {
                    throw ErroreApplicazione.datiNonValidi("FOTO_TROPPO_GRANDE",
                            "La foto ha troppi pixel: riducila e riprova", "foto");
                }
                BufferedImage originale = lettore.read(0);
                // Il telefono spesso salva la foto "sdraiata" e scrive nell'EXIF come va girata.
                // L'EXIF poi sparisce, quindi la rotazione va applicata adesso ai pixel.
                int orientamento = orientamento(contenuto);
                BufferedImage grande = raddrizza(ridimensiona(originale, LATO_GRANDE), orientamento);
                return new Risultato(jpeg(grande), jpeg(ridimensiona(grande, LATO_MINIATURA)));
            } finally {
                lettore.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ErroreApplicazione errore) {
                throw errore;
            }
            throw nonValida();
        }
    }

    /** Il valore EXIF "Orientation" (da 1 a 8); 1, cioè "già dritta", se manca o non si legge. */
    static int orientamento(byte[] contenuto) {
        try {
            for (ExifIFD0Directory dati : ImageMetadataReader.readMetadata(new ByteArrayInputStream(contenuto))
                    .getDirectoriesOfType(ExifIFD0Directory.class)) {
                Integer valore = dati.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
                if (valore != null && valore >= 1 && valore <= 8) {
                    return valore;
                }
            }
        } catch (ImageProcessingException | IOException | RuntimeException e) {
            // EXIF rovinato: la foto va bene lo stesso, semplicemente non la giriamo
        }
        return 1;
    }

    /** Ruota e/o specchia l'immagine secondo l'orientamento EXIF. */
    private static BufferedImage raddrizza(BufferedImage origine, int orientamento) {
        if (orientamento == 1) {
            return origine;
        }
        int l = origine.getWidth();
        int a = origine.getHeight();
        boolean scambiaLati = orientamento >= 5;
        BufferedImage nuova = new BufferedImage(scambiaLati ? a : l, scambiaLati ? l : a, BufferedImage.TYPE_INT_RGB);
        // Dove finisce il punto (x, y): sono i numeri della matrice (m00, m10, m01, m11, spostamentoX, spostamentoY)
        AffineTransform trasformazione = switch (orientamento) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, l, 0);   // specchiata
            case 3 -> new AffineTransform(-1, 0, 0, -1, l, a);  // capovolta
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, a);   // specchiata sottosopra
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);    // trasposta
            case 6 -> new AffineTransform(0, 1, -1, 0, a, 0);   // da girare di 90° in senso orario
            case 7 -> new AffineTransform(0, -1, -1, 0, a, l);  // trasversa
            default -> new AffineTransform(0, -1, 1, 0, 0, l);  // 8: da girare di 90° in senso antiorario
        };
        Graphics2D g = nuova.createGraphics();
        try {
            g.drawImage(origine, trasformazione, null);
        } finally {
            g.dispose();
        }
        return nuova;
    }

    /** JPEG (FF D8 FF), PNG (89 'PNG') o WebP ('RIFF' ... 'WEBP'). */
    static boolean tipoRiconosciuto(byte[] b) {
        if (b == null || b.length < 12) {
            return false;
        }
        boolean jpeg = (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
        boolean png = (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
        boolean webp = b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
        return jpeg || png || webp;
    }

    private static ErroreApplicazione occupato() {
        return ErroreApplicazione.nonDisponibile("FOTO_OCCUPATO",
                "Stiamo elaborando molte foto in questo momento: riprova tra qualche secondo");
    }

    private static ErroreApplicazione nonValida() {
        return ErroreApplicazione.datiNonValidi("FOTO_NON_VALIDA",
                "Una delle foto non è valida: usa file JPEG, PNG o WebP", "foto");
    }

    /** Ridisegna l'immagine in RGB (le trasparenze diventano bianco) senza superare il lato massimo. */
    private static BufferedImage ridimensiona(BufferedImage origine, int latoMax) {
        double scala = Math.min(1.0, (double) latoMax / Math.max(origine.getWidth(), origine.getHeight()));
        int larghezza = Math.max(1, (int) Math.round(origine.getWidth() * scala));
        int altezza = Math.max(1, (int) Math.round(origine.getHeight() * scala));
        BufferedImage nuova = new BufferedImage(larghezza, altezza, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = nuova.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, larghezza, altezza);
            g.drawImage(origine, 0, 0, larghezza, altezza, null);
        } finally {
            g.dispose();
        }
        return nuova;
    }

    private static byte[] jpeg(BufferedImage immagine) throws IOException {
        ImageWriter scrittore = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ByteArrayOutputStream uscita = new ByteArrayOutputStream();
             MemoryCacheImageOutputStream flusso = new MemoryCacheImageOutputStream(uscita)) {
            ImageWriteParam parametri = scrittore.getDefaultWriteParam();
            parametri.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parametri.setCompressionQuality(0.85f);
            scrittore.setOutput(flusso);
            // IIOImage senza metadati: nessun EXIF nel file finale
            scrittore.write(null, new IIOImage(immagine, null, null), parametri);
            flusso.flush();
            return uscita.toByteArray();
        } finally {
            scrittore.dispose();
        }
    }
}
