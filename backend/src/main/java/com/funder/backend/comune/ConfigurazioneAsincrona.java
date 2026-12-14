package com.funder.backend.comune;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Permette di fare certe cose "in sottofondo" (@Async), per esempio spedire le email:
 * la persona non deve aspettare che il server di posta risponda, e il tempo di risposta
 * non rivela se un'email è iscritta oppure no.
 */
@Configuration
@EnableAsync
public class ConfigurazioneAsincrona {
}
