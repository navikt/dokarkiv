package no.nav.dokarkiv.core.storage;

import java.io.InputStream;
import java.util.Collection;
import java.util.Set;

/// Laster opp objekter til bucket
public interface BucketStorageOperations {
	/// Streamer payload til bucket.
	///
	/// @param objectName   Navn på objektet som skal opprettes i bucket. Må være en unik ID, f.eks. dokumentfilId.
	/// @param inputStream  Payloaden som skal lastes opp.
	/// @param contentType  Content-Type til payloaden.
	/// @param crc32cBase64 Forventet crc32c-sjekksum av payloaden, base64-kodet big-endian.
	/// @return crc32c-sjekksum, antall bytes, opprettet tidspunkt for det opplastede objektet.
	/// @throws no.nav.dokarkiv.core.exceptions.InputValideringFeiletException hvis payload ikke matcher crc32cBase64.
	OpplastetDokumentfil uploadObject(String objectName, InputStream inputStream, String contentType, String crc32cBase64);

	/// Oppretter en kortlivet signert URL for direkte PUT til et objekt.
	SignertOpplasting signertOpplasting(String objectName, String contentType, String crc32cBase64, long antallBytes, long varighetSekunder);

	///
	/// @param objectName Navn på objektet som skal hentes
	/// @return crc32c-sjekksum, antall bytes, opprettet tidspunkt for det opplastede objektet.
	OpplastetDokumentfil getObjectMetadata(String objectName);

	/// Sjekker i ett batch-kall hvilke objectNames som eksisterer i bucket
	///
	/// @param objectNames navn på objektene som skal sjekkes.
	/// @return objectNames som finnes i bucket.
	Set<String> existsObjects(Collection<String> objectNames);

	/// Setter temporary hold på objectNames slik at de ikke kan slettes (f.eks. av lifecycle) eller endres.
	/// Objekter som allerede har hold blir ikke oppdatert på nytt.
	///
	/// @param objectNames navn på objektene som skal ha hold.
	/// @return antall objekter med hold
	int holdObjects(Collection<String> objectNames);
}
