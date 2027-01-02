package com.funder.backend.sicurezza;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.regex.Pattern;

/** Da dove arriva una richiesta: serve solo a contare i tentativi (vedi {@link Limitatore}). */
public final class IndirizzoDiRete {

    /** In un indirizzo IPv6 la prima metà (8 byte su 16) dice la rete di casa, la seconda il singolo dispositivo. */
    private static final int BYTE_DELLA_RETE = 8;
    /** Solo numeri e due punti: con un nome al posto dell'indirizzo, Java farebbe partire una ricerca in internet. */
    private static final Pattern IPV6 = Pattern.compile("[0-9a-fA-F:][0-9a-fA-F:.]*");

    private IndirizzoDiRete() {
    }

    /**
     * Con IPv4 l'indirizzo com'è. Con IPv6 solo la rete: un abbonamento ha miliardi di indirizzi,
     * e basterebbe cambiarne uno a ogni tentativo per non arrivare mai al limite.
     */
    public static String di(HttpServletRequest richiesta) {
        return perContare(richiesta.getRemoteAddr());
    }

    static String perContare(String indirizzo) {
        if (indirizzo == null || !indirizzo.contains(":")) { // i due punti li ha solo un IPv6
            return indirizzo;
        }
        String soloNumeri = indirizzo.replaceFirst("%.*", ""); // «%en0» dice solo da quale presa è arrivato
        if (!IPV6.matcher(soloNumeri).matches()) {
            return indirizzo; // non è un indirizzo vero: si conta così com'è
        }
        try {
            byte[] numeri = InetAddress.getByName(soloNumeri).getAddress();
            if (numeri.length == 4) { // un IPv4 scritto come IPv6 (::ffff:1.2.3.4)
                return InetAddress.getByAddress(numeri).getHostAddress();
            }
            Arrays.fill(numeri, BYTE_DELLA_RETE, numeri.length, (byte) 0);
            return InetAddress.getByAddress(numeri).getHostAddress() + "/64";
        } catch (UnknownHostException e) {
            return indirizzo;
        }
    }
}
