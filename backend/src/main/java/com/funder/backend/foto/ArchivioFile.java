package com.funder.backend.foto;

/**
 * Dove stanno i file. Oggi è una cartella del disco (ArchivioDisco); online sarà uno storage tipo S3:
 * il resto dell'app parla solo con questa interfaccia e non cambia.
 */
public interface ArchivioFile {

    /** Salva un file. Il percorso è relativo (es. "eventi/abc.jpg"). */
    void salva(String percorso, byte[] contenuto);

    /** Cancella un file; se non c'è più non è un errore. */
    void cancella(String percorso);
}
