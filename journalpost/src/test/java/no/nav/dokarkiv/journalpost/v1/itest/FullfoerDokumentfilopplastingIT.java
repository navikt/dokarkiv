package no.nav.dokarkiv.journalpost.v1.itest;

import no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand;
import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.core.exceptions.ApplicationProblemDetail;
import no.nav.dokarkiv.core.storage.InMemoryBucketStorage;
import no.nav.dokarkiv.core.util.Crc32c;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.DokumentfilTilstand;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.FullfoerDokumentfilopplastingResponse;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.InitierDokumentfilopplastingRequest;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.InitierDokumentfilopplastingResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.time.temporal.ChronoUnit.SECONDS;
import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.UNDER_OPPLASTING;
import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.LASTET_OPP;
import static no.nav.dokarkiv.core.util.Digest.sha256;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;
import static org.springframework.http.MediaType.APPLICATION_PDF_VALUE;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON;

class FullfoerDokumentfilopplastingIT extends AbstractJournalpostIT {

	private static final byte[] FIL = "Dokumentinnhold".getBytes(UTF_8);
	public static final String PATH_FULLFOER = "fullfoer";
	public static final String PATH_INITIER = "initier";

	@Autowired
	private InMemoryBucketStorage dokarkivMellomlagerBucketStorage;

	@AfterEach
	void resetDatabaseOgBucket() {
		dokumentfilopplastingTestRepository.deleteAll();
		commitAndStartNewTransaction();
		dokarkivMellomlagerBucketStorage.clear();
	}

	@Test
	void shouldFullfoereDirekteOpplasting() {
		var initiert = initier();
		lastOpp(initiert.dokumentfilId());

		var response = restTemplate.exchange(apiDokumentFilPath(initiert.dokumentfilId().toString(), PATH_FULLFOER),
				POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), FullfoerDokumentfilopplastingResponse.class);

		assertThat(response.getStatusCode()).isEqualTo(OK);
		assertThat(response.getHeaders().getContentType()).isEqualTo(APPLICATION_JSON);
		var body = response.getBody();
		assertThat(body).isNotNull();
		assertThat(body.dokumentfilId()).isEqualTo(initiert.dokumentfilId());
		assertThat(body.dokumentfilId().version()).isEqualTo(7);
		assertThat(body.eksternDokumentReferanseId()).isEqualTo(initiert.eksternDokumentReferanseId());
		assertThat(body.mediaType()).isEqualTo(APPLICATION_PDF_VALUE);
		assertThat(body.crc32c()).isEqualTo(Crc32c.base64(FIL));
		assertThat(body.stoerrelse()).isEqualTo(FIL.length);
		assertThat(body.tilstand()).isEqualTo(DokumentfilTilstand.LASTET_OPP);
		assertThat(body.datoOpprettet()).isEqualTo(initiert.datoOpprettet());
		assertThat(body.datoSistEndret()).isAfter(initiert.datoSistEndret());
		assertThat(body.datoSistEndret()).isCloseTo(LocalDateTime.now(), within(5, SECONDS));

		commitAndStartNewTransaction();

		var lagret = dokumentfilopplastingTestRepository.findById(body.dokumentfilId()).orElseThrow();
		assertThat(lagret.getTilstand()).isEqualTo(LASTET_OPP);
		assertThat(lagret.getDatoLastetOpp()).isCloseTo(LocalDateTime.now(), within(5, SECONDS));
		assertThat(lagret.getDatoEndret()).isEqualTo(body.datoSistEndret());
		assertThat(lagret.getEndretKildeNavn()).isEqualTo("dokarkiv-itest");
		assertThat(lagret.getAntallBytes()).isEqualTo(FIL.length);
		assertThat(lagret.getCrc32cSjekksum()).containsExactly(Crc32c.digest(FIL));
		assertThat(lagret.getSha256Sjekksum()).isNull();
		assertThat(lagret.getOpplastingUrl()).isEqualTo(initiert.opplasting().url().toString());
		assertThat(dokarkivMellomlagerBucketStorage.isHeld(body.dokumentfilId().toString())).isFalse();

		var retry = restTemplate.exchange(apiDokumentFilPath(body.dokumentfilId().toString(), PATH_FULLFOER),
				POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), String.class);
		assertThat(retry.getStatusCode()).isEqualTo(OK);
		assertThat(retry.getHeaders().getContentType()).isEqualTo(APPLICATION_JSON);
		var json = mapper.readTree(retry.getBody());
		assertThat(json.size()).isEqualTo(8);
		assertThat(json.has("dokumentfilId")).isTrue();
		assertThat(json.has("opplasting")).isFalse();
		assertThat(json.has("dokumentFilId")).isFalse();
		assertThat(json.get("tilstand").asString()).isEqualTo("LASTET_OPP");
	}

	@ParameterizedTest
	@CsvSource({
			"ugyldig",
			"1z-1-1-1-1",
			"41ff35f0-dae9-41f8-80b0-4137592c16ca-extra"
	})
	void shouldReturnBadRequestForInvalidUuid(String dokumentfilId) {
		String path = apiDokumentFilPath(dokumentfilId, PATH_FULLFOER);
		var response = restTemplate.exchange(path,
				POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), String.class);
		assertProblemResponse(response, BAD_REQUEST, path, "dokumentfilId i path må være en gyldig UUID");
		assertThat(dokumentfilopplastingTestRepository.findAll()).isEmpty();
	}

	@Test
	void shouldReturnNotFoundForUnknownUuid() {
		UUID dokumentfilId = UUID.randomUUID();
		String path = apiDokumentFilPath(dokumentfilId.toString(), PATH_FULLFOER);
		var response = restTemplate.exchange(path,
				POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), String.class);
		assertProblemResponse(response, NOT_FOUND, path, "dokumentfilId=%s finnes ikke i databasen".formatted(dokumentfilId));
	}

	@Test
	void shouldReturnConflictWithoutChangingMetadataWhenObjectIsMissing() {
		var initiert = initier();
		var foer = dokumentfilopplastingTestRepository.findById(initiert.dokumentfilId()).orElseThrow();
		String path = apiDokumentFilPath(initiert.dokumentfilId().toString(), PATH_FULLFOER);
		var response = restTemplate.exchange(path,
				POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), String.class);
		assertProblemResponse(response, CONFLICT, path,
				"dokumentfilId=%s finnes ikke i dokarkivmellomlager".formatted(initiert.dokumentfilId()));
		commitAndStartNewTransaction();
		assertThat(dokumentfilopplastingTestRepository.findById(initiert.dokumentfilId()).orElseThrow())
				.usingRecursiveComparison().isEqualTo(foer);
	}

	@ParameterizedTest
	@EnumSource(value = DokumentfilopplastingTilstand.class, names = "UNDER_OPPLASTING", mode = EnumSource.Mode.EXCLUDE)
	void shouldReturnExistingMetadataWithoutObjectForOtherStates(DokumentfilopplastingTilstand tilstand) {
		var opplasting = new Dokumentfilopplasting(UUID.randomUUID(), UUID.randomUUID().toString(),
				APPLICATION_PDF_VALUE, Crc32c.digest(FIL), "itest", LocalDateTime.now().plusMinutes(2));
		opplasting.markerLastetOpp(FIL.length, sha256(FIL), LocalDateTime.now(), "opprinnelig-kilde");
		opplasting.setTilstand(tilstand);
		dokumentfilopplastingTestRepository.persistAndFlush(opplasting);
		commitAndStartNewTransaction();
		var foer = dokumentfilopplastingTestRepository.findById(opplasting.getDokumentfilId()).orElseThrow();

		for (int i = 0; i < 2; i++) {
			var response = restTemplate.exchange(apiDokumentFilPath(opplasting.getDokumentfilId().toString(), PATH_FULLFOER),
					POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), FullfoerDokumentfilopplastingResponse.class);
			assertThat(response.getStatusCode()).isEqualTo(OK);
			assertThat(response.getBody().tilstand()).hasToString(tilstand.name());
			assertThat(response.getBody().datoSistEndret()).isEqualTo(foer.getDatoEndret());
			assertThat(response.getBody().datoOpprettet()).isEqualTo(foer.getDatoOpprettet());
			assertThat(response.getBody().stoerrelse()).isEqualTo(foer.getAntallBytes());
			assertThat(response.getBody().crc32c()).isEqualTo(Crc32c.base64(FIL));
		}
		commitAndStartNewTransaction();
		assertThat(dokumentfilopplastingTestRepository.findById(opplasting.getDokumentfilId()).orElseThrow())
				.usingRecursiveComparison().isEqualTo(foer);
	}

	@Test
	void shouldFullfoereWithoutOpplastingUrlAndPreserveExistingMetadata() {
		var opplasting = new Dokumentfilopplasting(UUID.randomUUID(), UUID.randomUUID().toString(),
				APPLICATION_PDF_VALUE, Crc32c.digest(FIL), "itest", LocalDateTime.now().plusMinutes(2),
				null, (long) FIL.length);
		opplasting.markerLastetOpp(FIL.length, sha256(FIL), LocalDateTime.now().minusMinutes(1), "opprinnelig-kilde");
		opplasting.setTilstand(UNDER_OPPLASTING);
		dokumentfilopplastingTestRepository.persist(opplasting);
		commitAndStartNewTransaction();
		lastOpp(opplasting.getDokumentfilId());

		var response = restTemplate.exchange(apiDokumentFilPath(opplasting.getDokumentfilId().toString().toUpperCase(java.util.Locale.ROOT), PATH_FULLFOER),
				POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), FullfoerDokumentfilopplastingResponse.class);
		assertThat(response.getStatusCode()).isEqualTo(OK);
		assertThat(response.getBody().tilstand()).hasToString("LASTET_OPP");
		commitAndStartNewTransaction();
		var lagret = dokumentfilopplastingTestRepository.findById(opplasting.getDokumentfilId()).orElseThrow();
		assertThat(lagret.getOpplastingUrl()).isNull();
		assertThat(lagret.getAntallBytes()).isEqualTo(FIL.length);
		assertThat(lagret.getSha256Sjekksum()).containsExactly(sha256(FIL));
	}

	@Test
	void shouldReturnExistingFailedUploadWithoutSize() {
		var opplasting = new Dokumentfilopplasting(UUID.randomUUID(), UUID.randomUUID().toString(),
				APPLICATION_PDF_VALUE, Crc32c.digest(FIL), "itest", LocalDateTime.now());
		opplasting.setTilstand(DokumentfilopplastingTilstand.FEILET);
		dokumentfilopplastingTestRepository.persist(opplasting);
		commitAndStartNewTransaction();
		var response = restTemplate.exchange(apiDokumentFilPath(opplasting.getDokumentfilId().toString(), PATH_FULLFOER),
				POST, new HttpEntity<>(createHeadersWithClientCredentialToken()), FullfoerDokumentfilopplastingResponse.class);
		assertThat(response.getStatusCode()).isEqualTo(OK);
		assertThat(response.getBody().stoerrelse()).isNull();
		assertThat(response.getBody().tilstand()).hasToString("FEILET");
	}

	@Test
	void shouldRequireAuthentication() {
		var initiert = initier();
		var response = restTemplate.exchange(apiDokumentFilPath(initiert.dokumentfilId().toString(), PATH_FULLFOER),
				POST, HttpEntity.EMPTY, String.class);
		assertThat(response.getStatusCode()).isEqualTo(UNAUTHORIZED);
		commitAndStartNewTransaction();
		assertThat(dokumentfilopplastingTestRepository.findById(initiert.dokumentfilId()).orElseThrow().getTilstand())
				.isEqualTo(UNDER_OPPLASTING);
	}

	private InitierDokumentfilopplastingResponse initier() {
		HttpHeaders headers = createHeadersWithClientCredentialToken();
		headers.set("Idempotency-Key", UUID.randomUUID().toString());
		var response = restTemplate.exchange(apiDokumentFilPath(PATH_INITIER), POST,
				new HttpEntity<>(new InitierDokumentfilopplastingRequest(APPLICATION_PDF_VALUE, FIL.length, Crc32c.base64(FIL)), headers),
				InitierDokumentfilopplastingResponse.class);
		assertThat(response.getStatusCode()).isEqualTo(CREATED);
		return response.getBody();
	}

	private void assertProblemResponse(ResponseEntity<String> response, HttpStatus status, String path, String detail) {
		assertThat(response.getStatusCode()).isEqualTo(status);
		assertThat(response.getHeaders().getContentType()).isEqualTo(APPLICATION_PROBLEM_JSON);
		var json = mapper.readTree(response.getBody());
		assertThat(json.get("type").asString()).isEqualTo("about:blank");
		assertThat(json.get("title").asString()).isEqualTo(status.getReasonPhrase());
		assertThat(json.get("status").asInt()).isEqualTo(status.value());
		assertThat(json.get("detail").asString()).isEqualTo(detail);
		assertThat(json.get("instance").asString()).isEqualTo(path);
		assertThat(json.get("message").asString()).isEqualTo(detail);
		assertThat(json.get("error").asString()).isEqualTo(status.getReasonPhrase());
		assertThat(json.get("path").asString()).isEqualTo(path);
		assertThat(ZonedDateTime.parse(json.get("timestamp").asString()).toLocalDateTime())
				.isCloseTo(LocalDateTime.now(), within(5, SECONDS));
		assertThat(response.getBody()).doesNotContain("stackTrace", "trace", "cause", "Failed to convert", "java.lang.");
		var body = mapper.readValue(response.getBody(), ApplicationProblemDetail.class);
		assertThat(body.getStatus()).isEqualTo(status.value());
		assertThat(body.getMessage()).isEqualTo(body.getDetail());
		assertThat(body.getPath()).isEqualTo(body.getInstance());
	}

	private void lastOpp(UUID dokumentfilId) {
		dokarkivMellomlagerBucketStorage.uploadObject(dokumentfilId.toString(),
				new ByteArrayInputStream(FIL), APPLICATION_PDF_VALUE, Crc32c.base64(FIL));
	}

}
