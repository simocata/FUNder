package com.funder.backend.foto;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Le foto del telefono vanno raddrizzate secondo l'EXIF, che poi sparisce. */
class OrientamentoFotoTest {

    private final ElaboratoreImmagini elaboratore = new ElaboratoreImmagini();

    /** Quattro riquadri colorati: R(osso) G (verde) sopra, B(lu) W (bianco) sotto. Si legge come appare dopo. */
    @ParameterizedTest(name = "orientamento {0} -> {1}")
    @CsvSource({"1,RGBW", "2,GRWB", "3,WBGR", "4,BWRG", "5,RBGW", "6,BRWG", "7,WGBR", "8,GWRB"})
    void ogniOrientamentoVieneRaddrizzato(int orientamento, String atteso) throws IOException {
        ElaboratoreImmagini.Risultato risultato = elaboratore.elabora(fotoConExif(orientamento));

        for (byte[] jpeg : List.of(risultato.grande(), risultato.miniatura())) {
            BufferedImage esito = ImageIO.read(new ByteArrayInputStream(jpeg));
            // Con gli orientamenti da 5 a 8 larghezza e altezza si scambiano
            assertThat(esito.getWidth()).isEqualTo(orientamento >= 5 ? 40 : 80);
            assertThat(quadranti(esito)).isEqualTo(atteso);
            assertThat(ElaboratoreImmagini.orientamento(jpeg)).isEqualTo(1); // l'EXIF non c'è più
        }
    }

    private static String quadranti(BufferedImage i) {
        StringBuilder s = new StringBuilder();
        for (int y : new int[] {i.getHeight() / 4, i.getHeight() * 3 / 4}) {
            for (int x : new int[] {i.getWidth() / 4, i.getWidth() * 3 / 4}) {
                Color c = new Color(i.getRGB(x, y));
                boolean r = c.getRed() > 128, g = c.getGreen() > 128, b = c.getBlue() > 128;
                s.append(r && g && b ? 'W' : r ? 'R' : g ? 'G' : 'B');
            }
        }
        return s.toString();
    }

    private static byte[] fotoConExif(int orientamento) throws IOException {
        BufferedImage immagine = new BufferedImage(80, 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = immagine.createGraphics();
        Color[] colori = {Color.RED, Color.GREEN, Color.BLUE, Color.WHITE};
        for (int i = 0; i < 4; i++) {
            g.setColor(colori[i]);
            g.fillRect((i % 2) * 40, (i / 2) * 20, 40, 20);
        }
        g.dispose();
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(immagine, "jpeg", jpeg);

        // Segmento APP1 con un solo dato EXIF: Orientation (tag 0x0112), inserito subito dopo l'inizio del JPEG
        byte[] exif = {
            (byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0,
            'M', 'M', 0, 42, 0, 0, 0, 8,
            0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientamento, 0, 0,
            0, 0, 0, 0};
        ByteArrayOutputStream foto = new ByteArrayOutputStream();
        byte[] originale = jpeg.toByteArray();
        foto.write(originale, 0, 2);
        foto.write(exif);
        foto.write(originale, 2, originale.length - 2);
        return foto.toByteArray();
    }
}
