package com.funder.backend.foto;

import com.funder.backend.comune.ErroreApplicazione;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/** Salva e cancella i file delle foto, tenendoli allineati con quello che il database conferma. */
@Service
@RequiredArgsConstructor
public class FotoService {

    /** Massimo per ogni foto di un evento (il limite vero lo applica anche Spring, vedi application.properties). */
    public static final long MAX_BYTE = 5L * 1024 * 1024;

    private final ArchivioFile archivio;
    private final ElaboratoreImmagini elaboratore;

    /** Una foto già salvata sul disco, in attesa di essere collegata a un evento. */
    public record FotoSalvata(String percorso, String percorsoMiniatura) {
    }

    /**
     * Controlla, rielabora e salva le foto ricevute. Se la transazione del database poi fallisce,
     * i file appena scritti vengono tolti.
     */
    public List<FotoSalvata> salva(List<MultipartFile> file) {
        return salvaElaborate(elabora(file));
    }

    /**
     * Controlla e rielabora le foto ricevute, senza salvarle (il lavoro pesante: va fatto una volta sola,
     * anche quando le stesse foto servono a più eventi, come nelle ripetizioni settimanali).
     * Si controllano TUTTE prima di scrivere qualsiasi file.
     */
    public List<ElaboratoreImmagini.Risultato> elabora(List<MultipartFile> file) {
        List<ElaboratoreImmagini.Risultato> elaborate = new ArrayList<>();
        for (MultipartFile f : file) {
            if (f.getSize() > MAX_BYTE) {
                throw ErroreApplicazione.datiNonValidi("FOTO_TROPPO_GRANDE",
                        "Ogni foto può pesare al massimo 5 MB", "foto");
            }
            try {
                elaborate.add(elaboratore.elabora(f.getBytes()));
            } catch (IOException e) {
                throw ErroreApplicazione.datiNonValidi("FOTO_NON_VALIDA", "Non riesco a leggere una delle foto", "foto");
            }
        }
        return elaborate;
    }

    /** Scrive sul disco foto già elaborate, con nomi nuovi: ogni chiamata produce file suoi. */
    public List<FotoSalvata> salvaElaborate(List<ElaboratoreImmagini.Risultato> elaborate) {
        List<FotoSalvata> salvate = new ArrayList<>();
        for (ElaboratoreImmagini.Risultato r : elaborate) {
            String nome = UUID.randomUUID().toString(); // mai il nome originale del file
            FotoSalvata foto = new FotoSalvata("eventi/" + nome + ".jpg", "eventi/" + nome + "-mini.jpg");
            archivio.salva(foto.percorso(), r.grande());
            archivio.salva(foto.percorsoMiniatura(), r.miniatura());
            salvate.add(foto);
        }
        togliSeLaTransazioneFallisce(salvate);
        return salvate;
    }

    /** Peso massimo della foto profilo. */
    public static final long MAX_BYTE_PROFILO = 2L * 1024 * 1024;

    /** La foto profilo: una sola versione, al massimo 400 px, in JPEG senza EXIF. Restituisce il percorso. */
    public String salvaProfilo(MultipartFile file) {
        if (file.getSize() > MAX_BYTE_PROFILO) {
            throw ErroreApplicazione.datiNonValidi("FOTO_TROPPO_GRANDE", "La foto profilo può pesare al massimo 2 MB", "foto");
        }
        ElaboratoreImmagini.Risultato risultato;
        try {
            risultato = elaboratore.elabora(file.getBytes());
        } catch (IOException e) {
            throw ErroreApplicazione.datiNonValidi("FOTO_NON_VALIDA", "Non riesco a leggere la foto", "foto");
        }
        String percorso = "profili/" + UUID.randomUUID() + ".jpg";
        archivio.salva(percorso, risultato.miniatura());
        togliSeLaTransazioneFallisce(List.of(new FotoSalvata(percorso, percorso)));
        return percorso;
    }

    /** La copertina del profilo: una sola versione, larga al massimo 1600 px, in JPEG senza EXIF. */
    public String salvaCopertina(MultipartFile file) {
        if (file.getSize() > MAX_BYTE) {
            throw ErroreApplicazione.datiNonValidi("FOTO_TROPPO_GRANDE", "La copertina può pesare al massimo 5 MB", "foto");
        }
        ElaboratoreImmagini.Risultato risultato;
        try {
            risultato = elaboratore.elabora(file.getBytes());
        } catch (IOException e) {
            throw ErroreApplicazione.datiNonValidi("FOTO_NON_VALIDA", "Non riesco a leggere la foto", "foto");
        }
        String percorso = "copertine/" + UUID.randomUUID() + ".jpg";
        archivio.salva(percorso, risultato.grande());
        togliSeLaTransazioneFallisce(List.of(new FotoSalvata(percorso, percorso)));
        return percorso;
    }

    /** Cancella i file DOPO che il database ha confermato (se la transazione fallisce, restano dove sono). */
    public void cancellaDopoCommit(List<String> percorsi) {
        if (percorsi.isEmpty()) {
            return;
        }
        List<String> copia = List.copyOf(percorsi);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            copia.forEach(archivio::cancella);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                copia.forEach(archivio::cancella);
            }
        });
    }

    private void togliSeLaTransazioneFallisce(List<FotoSalvata> salvate) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int stato) {
                if (stato != STATUS_COMMITTED) {
                    salvate.forEach(f -> {
                        archivio.cancella(f.percorso());
                        archivio.cancella(f.percorsoMiniatura());
                    });
                }
            }
        });
    }
}
