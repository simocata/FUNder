package com.funder.backend.email;

import com.funder.backend.comune.Testi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Il "postino": spedisce le email. In sviluppo finiscono in Mailpit (http://localhost:8025). */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServizioEmail {

    private final JavaMailSender mailSender;

    @Value("${funder.email.mittente}")
    private String mittente;

    @Async // in sottofondo: chi si registra non aspetta il server di posta
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void invia(EmailDaInviare email) {
        SimpleMailMessage messaggio = new SimpleMailMessage();
        messaggio.setFrom(mittente);
        messaggio.setTo(email.destinatario());
        messaggio.setSubject(Testi.suUnaRiga(email.oggetto())); // un a capo qui finirebbe tra le intestazioni
        messaggio.setText(email.testo());
        try {
            mailSender.send(messaggio);
        } catch (MailException e) {
            // L'account è già salvato: non blocchiamo la persona, ma lo scriviamo nel log
            log.error("Email \"{}\" non inviata: {}", email.oggetto(), e.getClass().getSimpleName());
        }
    }
}
