package com.funder.backend.sicurezza;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IndirizzoDiReteTest {

    @Test
    void conIPv6ContaLaReteENonIlSingoloDispositivo() {
        String casa = IndirizzoDiRete.perContare("2001:db8:aa:1::1");
        assertThat(IndirizzoDiRete.perContare("2001:db8:aa:1:f00:ba4:1234:5678")).isEqualTo(casa);
        assertThat(IndirizzoDiRete.perContare("2001:db8:aa:1::1%en0")).isEqualTo(casa);
        assertThat(IndirizzoDiRete.perContare("2001:db8:aa:2::1")).isNotEqualTo(casa);
    }

    @Test
    void conIPv4RestaComE() {
        assertThat(IndirizzoDiRete.perContare("203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(IndirizzoDiRete.perContare("::ffff:203.0.113.7")).isEqualTo("203.0.113.7"); // lo stesso, scritto in un altro modo
    }

    @Test
    void unIndirizzoStranoNonFaDanni() {
        for (String strano : new String[] {"non:e:un:indirizzo", "1:2:3", "::localhost", "a:b.example.com", ""}) {
            assertThat(IndirizzoDiRete.perContare(strano)).isEqualTo(strano);
        }
        assertThat(IndirizzoDiRete.perContare(null)).isNull();
    }
}
