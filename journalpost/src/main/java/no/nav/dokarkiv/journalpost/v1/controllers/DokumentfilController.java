package no.nav.dokarkiv.journalpost.v1.controllers;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.stelvio.RequestContextUtil;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.LastOppDokumentfilResponse;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.InitierDokumentfilopplastingRequest;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.InitierDokumentfilopplastingResponse;
import no.nav.dokarkiv.journalpost.v1.services.InitierDokumentfilopplastingResult;
import no.nav.dokarkiv.journalpost.v1.services.InitierDokumentfilopplastingService;
import no.nav.dokarkiv.journalpost.v1.services.LastOppDokumentfilResult;
import no.nav.dokarkiv.journalpost.v1.services.LastOppDokumentfilService;
import no.nav.dokarkiv.journalpost.v1.swagger.SwaggerInitierDokumentfilopplasting;
import no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil;
import no.nav.dokarkiv.journalpost.v1.validators.Crc32cContentDigest;
import no.nav.dokarkiv.journalpost.v1.validators.InitierDokumentfilopplastingValidator;
import no.nav.security.token.support.core.api.Protected;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.InputStream;

import static no.nav.dokarkiv.core.MDCConstants.MDC_CONSUMER_ID;
import static no.nav.dokarkiv.core.MDCConstants.MDC_USER_ID;
import static no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil.DOCS_HEADER_CONTENT_DIGEST;
import static no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil.DOCS_HEADER_CONTENT_TYPE;
import static no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil.DOCS_HEADER_IDEMPOTENCY_KEY;
import static no.nav.dokarkiv.journalpost.v1.validators.LastOppDokumentfilValidator.validate;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.HttpStatus.CREATED;

@Slf4j
@Protected
@RestController
@Tag(name = "journalpostapi - dokumentfil", description = "Tjenester for Dokumentfil")
@RequestMapping({"/rest/journalpostapi/v1/dokumentfil"})
public class DokumentfilController {

	private final LastOppDokumentfilService lastOppDokumentFilService;
	private final InitierDokumentfilopplastingService initierDokumentfilopplastingService;

	public DokumentfilController(LastOppDokumentfilService lastOppDokumentFilService,
								 InitierDokumentfilopplastingService initierDokumentfilopplastingService) {
		this.lastOppDokumentFilService = lastOppDokumentFilService;
		this.initierDokumentfilopplastingService = initierDokumentfilopplastingService;
	}

	@SwaggerLastOppDokumentfil
	@PostMapping
	public ResponseEntity<LastOppDokumentfilResponse> lastOppDokumentFil(
			@Parameter(description = DOCS_HEADER_CONTENT_TYPE, example = "application/pdf", required = true)
			@RequestHeader(value = CONTENT_TYPE) String contentType,
			@Parameter(description = DOCS_HEADER_CONTENT_DIGEST, example = "crc32c=:mihUuA==:", required = true)
			@RequestHeader(value = "Content-Digest") String contentDigestHeader,
			@Parameter(description = DOCS_HEADER_IDEMPOTENCY_KEY, example = "41ff35f0-dae9-41f8-80b0-4137592c16ca", required = true, schema = @Schema(maxLength = 512))
			@RequestHeader(value = "Idempotency-Key") String idempotencyKey,
			InputStream requestBody) {
		RequestContextUtil.createAndSetUsername(MDC.get(MDC_USER_ID), MDC.get(MDC_CONSUMER_ID));
		Crc32cContentDigest crc32cContentDigest = validate(contentType, contentDigestHeader, idempotencyKey);

		log.info("lastOppDokumentfil har mottatt kall for å laste opp en dokumentfil med eksternDokumentReferanseId={}, crc32c={}",
				idempotencyKey, crc32cContentDigest.base64());

		LastOppDokumentfilResult lastOppDokumentFilResult = lastOppDokumentFilService.lastOppDokumentfil(idempotencyKey, crc32cContentDigest, contentType, requestBody);

		switch (lastOppDokumentFilResult.utfall()) {
			case TEKNISK_RETRY ->
					log.info("lastOppDokumentfil mottok et nettverk-retry for allerede fullført opplasting med eksternDokumentReferanseId={}, dokumentfilId={}",
							lastOppDokumentFilResult.eksternDokumentReferanseId(), lastOppDokumentFilResult.dokumentfilId());
			case LASTET_OPP ->
					log.info("lastOppDokumentfil har lastet opp eksternDokumentReferanseId={}, dokumentfilId={}",
							lastOppDokumentFilResult.eksternDokumentReferanseId(), lastOppDokumentFilResult.dokumentfilId());
		}

		return ResponseEntity.status(CREATED)
				.body(LastOppDokumentfilResponse.fra(lastOppDokumentFilResult));
	}

	@SwaggerInitierDokumentfilopplasting
	@PostMapping("/initier")
	public ResponseEntity<InitierDokumentfilopplastingResponse> initierDokumentfilopplasting(
			@Parameter(description = DOCS_HEADER_IDEMPOTENCY_KEY, example = "41ff35f0-dae9-41f8-80b0-4137592c16ca", required = true, schema = @Schema(maxLength = 512))
			@RequestHeader(value = "Idempotency-Key") String idempotencyKey,
			@RequestBody InitierDokumentfilopplastingRequest request) {
		RequestContextUtil.createAndSetUsername(MDC.get(MDC_USER_ID), MDC.get(MDC_CONSUMER_ID));
		var validertRequest = InitierDokumentfilopplastingValidator.validate(idempotencyKey, request);
		log.info("initierDokumentfilopplasting gjør klar en signert url for eksternDokumentReferanseId={}, crc32c={}",
				idempotencyKey, validertRequest.crc32c().base64());

		InitierDokumentfilopplastingResult result = initierDokumentfilopplastingService.initierDokumentfilopplasting(validertRequest);

		switch (result.utfall()) {
			case TEKNISK_RETRY ->
					log.info("initierDokumentfilopplasting mottok et nettverk-retry for initiert opplasting med eksternDokumentReferanseId={}, dokumentfilId={}",
							result.eksternDokumentReferanseId(), result.dokumentfilId());
			case SIGNERT_URL_PRODUSERT ->
					log.info("initierDokumentfilopplasting har produsert signert url for eksternDokumentReferanseId={}, dokumentfilId={}",
							result.eksternDokumentReferanseId(), result.dokumentfilId());
		}
		return ResponseEntity.status(CREATED)
				.body(InitierDokumentfilopplastingResponse.fra(result));
	}

}
