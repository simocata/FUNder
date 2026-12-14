package com.funder.backend.evento;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;

/** Immagini finte per i test. */
public final class FotoDiProvaPubblica {

    private FotoDiProvaPubblica() {
    }

    public static byte[] png(int larghezza, int altezza) {
        return scrivi(larghezza, altezza, "png", BufferedImage.TYPE_INT_ARGB);
    }

    public static byte[] jpeg(int larghezza, int altezza) {
        return scrivi(larghezza, altezza, "jpg", BufferedImage.TYPE_INT_RGB);
    }

    private static byte[] scrivi(int larghezza, int altezza, String formato, int tipo) {
        BufferedImage immagine = new BufferedImage(larghezza, altezza, tipo);
        Graphics2D g = immagine.createGraphics();
        g.setColor(Color.ORANGE);
        g.fillRect(0, 0, larghezza, altezza);
        g.setColor(Color.BLUE);
        g.fillOval(larghezza / 4, altezza / 4, larghezza / 2, altezza / 2);
        g.dispose();
        try (ByteArrayOutputStream uscita = new ByteArrayOutputStream()) {
            ImageIO.write(immagine, formato, uscita);
            return uscita.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
