package no.nav.dokarkiv.journalpost.v1.itest;

import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.core.storage.InMemoryBucketStorage;
import no.nav.dokarkiv.core.util.Crc32c;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.LastOppDokumentfilResponse;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.DokumentfilTilstand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.Base64;
import java.util.UUID;

import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.LASTET_OPP;
import static no.nav.dokarkiv.core.util.Digest.sha256;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_CONTENT;
import static org.springframework.http.MediaType.APPLICATION_PDF;
import static org.springframework.http.MediaType.APPLICATION_PDF_VALUE;

class LastOppDokumentfilIT extends AbstractJournalpostIT {

	public static final byte[] DOKUMENT_FIL_PAYLOAD = "Dokumentinnhold".getBytes();

	@Autowired
	private InMemoryBucketStorage dokarkivMellomlagerBucketStorage;

	@AfterEach
	void resetDokumentfilopplastingDb() {
		dokumentfilopplastingTestRepository.deleteAll();
		commitAndStartNewTransaction();
		dokarkivMellomlagerBucketStorage.clear();
	}

	@Test
	void shouldReturnCreatedWhenValidRequest() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		String idempotencyKey = UUID.randomUUID().toString();
		byte[] sha256 = sha256(fil);
		byte[] crc32c = Crc32c.digest(fil);
		var headers = lagHeadere(idempotencyKey, crc32c);
		var requestEntity = new HttpEntity<>(fil, headers);

		var result = restTemplate.exchange(apiDokumentFilPath(), POST, requestEntity, LastOppDokumentfilResponse.class);

		assertThat(result.getStatusCode()).isEqualTo(CREATED);
		LastOppDokumentfilResponse lastOppDokumentFilResponse = result.getBody();
		UUID dokumentfilId = lastOppDokumentFilResponse.getDokumentfilId();
		assertThat(dokumentfilId).isNotNull();
		assertThat(lastOppDokumentFilResponse.getEksternDokumentReferanseId()).isEqualTo(idempotencyKey);
		assertThat(lastOppDokumentFilResponse.getMediaType()).isEqualTo(APPLICATION_PDF_VALUE);
		assertThat(lastOppDokumentFilResponse.getSha256()).containsExactly(sha256);
		assertThat(lastOppDokumentFilResponse.getCrc32c()).containsExactly(crc32c);
		assertThat(lastOppDokumentFilResponse.getStoerrelse()).isEqualTo(DOKUMENT_FIL_PAYLOAD.length);
		assertThat(lastOppDokumentFilResponse.getTilstand()).isEqualTo(DokumentfilTilstand.LASTET_OPP);
		assertThat(lastOppDokumentFilResponse.getDatoOpprettet()).isNotNull();
		assertThat(lastOppDokumentFilResponse.getDatoSistEndret()).isNotNull();

		commitAndStartNewTransaction();
		Dokumentfilopplasting dokumentfilopplasting = dokumentfilopplastingTestRepository.findById(dokumentfilId).orElseThrow();
		assertThat(dokumentfilopplasting.getEksternDokumentReferanseId()).isEqualTo(idempotencyKey);
		assertThat(dokumentfilopplasting.getMediaType()).isEqualTo(APPLICATION_PDF_VALUE);
		assertThat(dokumentfilopplasting.getSha256Sjekksum()).containsExactly(sha256);
		assertThat(dokumentfilopplasting.getCrc32cSjekksum()).containsExactly(crc32c);
		assertThat(dokumentfilopplasting.getTilstand()).isEqualTo(LASTET_OPP);
		assertThat(dokumentfilopplasting.getAntallBytes()).isEqualTo(fil.length);
		assertThat(dokumentfilopplasting.getDatoKlientLease()).isNotNull();
		assertThat(dokumentfilopplasting.getDatoOpprettet()).isNotNull();
		assertThat(dokumentfilopplasting.getOpprettetKildeNavn()).isEqualTo("dokarkiv-itest");
		assertThat(dokumentfilopplasting.getEndretKildeNavn()).isEqualTo("dokarkiv-itest");
		assertThat(dokarkivMellomlagerBucketStorage.getObject(dokumentfilopplasting.getDokumentfilId().toString())).isEqualTo(fil);
	}

	@Test
	void shouldReturnBadRequestWhenContentDigestIsMissing() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		var headers = lagHeadere(UUID.randomUUID().toString(), Crc32c.digest(fil));
		headers.remove("Content-Digest");
		var requestEntity = new HttpEntity<>(fil, headers);

		var result = restTemplate.exchange(apiDokumentFilPath(), POST, requestEntity, String.class);

		assertThat(result.getStatusCode()).isEqualTo(BAD_REQUEST);
		assertThat(result.getBody()).contains("Required header 'Content-Digest' is not present.");
	}

	@Test
	void shouldReturnBadRequestWhenContentTypeIsNotSupported() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		var headers = lagHeadere(UUID.randomUUID().toString(), Crc32c.digest(fil));
		headers.setContentType(MediaType.APPLICATION_YAML);
		var requestEntity = new HttpEntity<>(fil, headers);

		var result = restTemplate.exchange(apiDokumentFilPath(), POST, requestEntity, String.class);

		assertThat(result.getStatusCode()).isEqualTo(BAD_REQUEST);
		assertThat(result.getBody()).contains("Header Content-Type=application/yaml er ikke støttet.");
	}

	@Test
	void shouldReturnBadRequestWhenIdempotencyKeyIsMissing() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		var headers = lagHeadere(UUID.randomUUID().toString(), Crc32c.digest(fil));
		headers.remove("Idempotency-Key");
		var requestEntity = new HttpEntity<>(fil, headers);

		var result = restTemplate.exchange(apiDokumentFilPath(), POST, requestEntity, String.class);

		assertThat(result.getStatusCode()).isEqualTo(BAD_REQUEST);
		assertThat(result.getBody()).contains("Required header 'Idempotency-Key' is not present.");
	}

	@Test
	void shouldReturnBadRequestWhenContentDigestIsSha256() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		var headers = lagHeadere(UUID.randomUUID().toString(), Crc32c.digest(fil));
		headers.set("Content-Digest", "sha-256=:" + Base64.getEncoder().encodeToString(sha256(fil)) + ":");
		var requestEntity = new HttpEntity<>(fil, headers);

		var result = restTemplate.exchange(apiDokumentFilPath(), POST, requestEntity, String.class);

		assertThat(result.getStatusCode()).isEqualTo(BAD_REQUEST);
		assertThat(result.getBody()).contains("har ugyldig format. Forventet format er crc32c=");
		assertThat(dokumentfilopplastingTestRepository.findAll()).isEmpty();
	}

	@Test
	void shouldReturnBadRequestWhenCrc32cDoesNotMatchPayload() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		byte[] annenFil = "Et helt annet innhold".getBytes();
		var headers = lagHeadere("01a0ec79-f596-76e9-8e73-706f18ecde4d", Crc32c.digest(annenFil));
		var requestEntity = new HttpEntity<>(fil, headers);

		var result = restTemplate.exchange(apiDokumentFilPath(), POST, requestEntity, String.class);

		assertThat(result.getStatusCode()).isEqualTo(BAD_REQUEST);
		assertThat(result.getBody()).contains("crc32c-sjekksum av mottatt payload stemmer ikke med Content-Digest crc32c=" + Crc32c.base64(annenFil));
	}

	@Test
	void shouldReturnCreatedForIdempotentRetryOfSameFile() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		String idempotencyKey = UUID.randomUUID().toString();
		var headers = lagHeadere(idempotencyKey, Crc32c.digest(fil));

		var result1 = restTemplate.exchange(apiDokumentFilPath(), POST, new HttpEntity<>(fil, headers), LastOppDokumentfilResponse.class);
		assertThat(result1.getStatusCode()).isEqualTo(CREATED);
		LastOppDokumentfilResponse lastOppDokumentfilResponse1 = result1.getBody();
		assertThat(lastOppDokumentfilResponse1.getEksternDokumentReferanseId()).isEqualTo(idempotencyKey);

		var result2 = restTemplate.exchange(apiDokumentFilPath(), POST, new HttpEntity<>(fil, headers), LastOppDokumentfilResponse.class);
		assertThat(result2.getStatusCode()).isEqualTo(CREATED);
		LastOppDokumentfilResponse lastOppDokumentfilResponse2 = result2.getBody();
		assertThat(lastOppDokumentfilResponse2.getEksternDokumentReferanseId()).isEqualTo(idempotencyKey);
	}

	@Test
	void shouldReturnConflictWhenIdempotencyKeyIsUnderOpplasting() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		String idempotencyKey = "7d5002a9-e6cf-4453-acf0-05be1c178360";
		var naa = java.time.LocalDateTime.now();
		var dokumentfilopplasting = new Dokumentfilopplasting(UUID.randomUUID(), idempotencyKey, APPLICATION_PDF_VALUE, Crc32c.digest(fil), "itest", naa.plusMinutes(2));
		dokumentfilopplastingTestRepository.persist(dokumentfilopplasting);
		commitAndStartNewTransaction();

		var headers = lagHeadere(idempotencyKey, Crc32c.digest(fil));
		var result = restTemplate.exchange(apiDokumentFilPath(), POST, new HttpEntity<>(fil, headers), String.class);

		assertThat(result.getStatusCode()).isEqualTo(CONFLICT);
		assertThat(result.getBody()).contains("Idempotency-Key=7d5002a9-e6cf-4453-acf0-05be1c178360 brukes allerede av en opplasting som pågår");
	}

	@Test
	void shouldReturnUnprocessableWhenIdempotencyKeyHasDifferentContent() {
		byte[] fil = DOKUMENT_FIL_PAYLOAD;
		byte[] annenFil = "Et helt annet innhold enn forrige gang".getBytes();
		String idempotencyKey = "c999c42d-2125-4256-873a-ab205029584c";
		var naa = java.time.LocalDateTime.now();
		var dokumentfilopplasting = new Dokumentfilopplasting(UUID.randomUUID(), idempotencyKey, APPLICATION_PDF_VALUE, Crc32c.digest(annenFil), "itest", naa.plusMinutes(2));
		dokumentfilopplastingTestRepository.persist(dokumentfilopplasting);
		commitAndStartNewTransaction();

		var headers = lagHeadere(idempotencyKey, Crc32c.digest(fil));
		var result = restTemplate.exchange(apiDokumentFilPath(), POST, new HttpEntity<>(fil, headers), String.class);

		assertThat(result.getStatusCode()).isEqualTo(UNPROCESSABLE_CONTENT);
		assertThat(result.getBody()).contains("Idempotency-Key=c999c42d-2125-4256-873a-ab205029584c er allerede brukt for opplasting av et dokument med et annet innhold crc32c=" + Crc32c.base64(annenFil));
	}

	private HttpHeaders lagHeadere(String idempotencyKey, byte[] crc32c) {
		HttpHeaders headers = createHeadersWithClientCredentialToken();
		headers.setContentType(APPLICATION_PDF);
		headers.set("Content-Digest", "crc32c=:" + Base64.getEncoder().encodeToString(crc32c) + ":");
		headers.set("Idempotency-Key", idempotencyKey);
		return headers;
	}
}
