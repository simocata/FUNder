package com.funder.backend.foto;

import com.funder.backend.comune.ErroreApplicazione;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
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
    /** Oltre questi pixel (es. 8000 x 6000 = 48 milioni) rifiutiamo l'immagine senza nemmeno aprirla. */
    static final long MAX_PIXEL = 50_000_000L;

    public record Risultato(byte[] grande, byte[] miniatura) {
    }

    public Risultato elabora(byte[] contenuto) {
        if (!tipoRiconosciuto(contenuto)) {
            throw nonValida();
        }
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
                return new Risultato(jpeg(ridimensiona(originale, LATO_GRANDE)),
                        jpeg(ridimensiona(originale, LATO_MINIATURA)));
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
