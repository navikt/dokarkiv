package no.nav.dokarkiv.journalpost.v1.controllers;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.exceptions.ApplicationProblemDetail;
import no.nav.dokarkiv.core.exceptions.ApplicationServletExceptionHandler;
import no.nav.dokarkiv.core.exceptions.DokumentfilIkkeLastetOppException;
import no.nav.dokarkiv.core.exceptions.DokumentfilopplastingIkkeFunnetException;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.FullfoerDokumentfilopplastingResponse;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.InitierDokumentfilopplastingRequest;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.InitierDokumentfilopplastingResponse;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.LastOppDokumentfilResponse;
import no.nav.dokarkiv.journalpost.v1.services.FullfoerDokumentfilopplastingResult;
import no.nav.dokarkiv.journalpost.v1.services.FullfoerDokumentfilopplastingService;
import no.nav.dokarkiv.journalpost.v1.services.InitierDokumentfilopplastingResult;
import no.nav.dokarkiv.journalpost.v1.services.InitierDokumentfilopplastingService;
import no.nav.dokarkiv.journalpost.v1.services.LastOppDokumentfilResult;
import no.nav.dokarkiv.journalpost.v1.services.LastOppDokumentfilService;
import no.nav.dokarkiv.journalpost.v1.swagger.SwaggerFullfoerDokumentfilopplasting;
import no.nav.dokarkiv.journalpost.v1.swagger.SwaggerInitierDokumentfilopplasting;
import no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil;
import no.nav.dokarkiv.journalpost.v1.validators.Crc32cContentDigest;
import no.nav.dokarkiv.journalpost.v1.validators.InitierDokumentfilopplastingValidator;
import no.nav.security.token.support.core.api.Protected;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.io.InputStream;
import java.net.URI;
import java.util.UUID;

import static no.nav.dokarkiv.core.MDCConstants.MDC_CONSUMER_ID;
import static no.nav.dokarkiv.core.MDCConstants.MDC_USER_ID;
import static no.nav.dokarkiv.core.stelvio.RequestContextUtil.createAndSetUsername;
import static no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil.DOCS_HEADER_CONTENT_DIGEST;
import static no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil.DOCS_HEADER_CONTENT_TYPE;
import static no.nav.dokarkiv.journalpost.v1.swagger.SwaggerLastOppDokumentfil.DOCS_HEADER_IDEMPOTENCY_KEY;
import static no.nav.dokarkiv.journalpost.v1.validators.LastOppDokumentfilValidator.validate;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON;
import static org.springframework.web.servlet.HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE;

@Slf4j
@Protected
@RestController
@Tag(name = "journalpostapi - dokumentfil", description = "Tjenester for Dokumentfil")
@RequestMapping({"/rest/journalpostapi/v1/dokumentfil"})
public class DokumentfilController {

	private final LastOppDokumentfilService lastOppDokumentfilService;
	private final InitierDokumentfilopplastingService initierDokumentfilopplastingService;
	private final FullfoerDokumentfilopplastingService fullfoerDokumentfilopplastingService;
	private final ApplicationServletExceptionHandler applicationServletExceptionHandler;

	public DokumentfilController(LastOppDokumentfilService lastOppDokumentfilService,
								 InitierDokumentfilopplastingService initierDokumentfilopplastingService,
								 FullfoerDokumentfilopplastingService fullfoerDokumentfilopplastingService,
								 ApplicationServletExceptionHandler applicationServletExceptionHandler) {
		this.lastOppDokumentfilService = lastOppDokumentfilService;
		this.initierDokumentfilopplastingService = initierDokumentfilopplastingService;
		this.fullfoerDokumentfilopplastingService = fullfoerDokumentfilopplastingService;
		this.applicationServletExceptionHandler = applicationServletExceptionHandler;
	}

	@SwaggerLastOppDokumentfil
	@PostMapping
	public ResponseEntity<LastOppDokumentfilResponse> lastOppDokumentfil(
			@Parameter(description = DOCS_HEADER_CONTENT_TYPE, example = "application/pdf", required = true)
			@RequestHeader(value = CONTENT_TYPE) String contentType,
			@Parameter(description = DOCS_HEADER_CONTENT_DIGEST, example = "crc32c=:mihUuA==:", required = true)
			@RequestHeader(value = "Content-Digest") String contentDigestHeader,
			@Parameter(description = DOCS_HEADER_IDEMPOTENCY_KEY, example = "41ff35f0-dae9-41f8-80b0-4137592c16ca", required = true, schema = @Schema(maxLength = 512))
			@RequestHeader(value = "Idempotency-Key") String idempotencyKey,
			InputStream requestBody) {
		createAndSetUsername(MDC.get(MDC_USER_ID), MDC.get(MDC_CONSUMER_ID));
		Crc32cContentDigest crc32cContentDigest = validate(contentType, contentDigestHeader, idempotencyKey);

		log.info("lastOppDokumentfil har mottatt kall for å laste opp en dokumentfil med eksternDokumentReferanseId={}, crc32c={}",
				idempotencyKey, crc32cContentDigest.base64());

		LastOppDokumentfilResult lastOppDokumentFilResult = lastOppDokumentfilService.lastOppDokumentfil(idempotencyKey, crc32cContentDigest, contentType, requestBody);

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
		createAndSetUsername(MDC.get(MDC_USER_ID), MDC.get(MDC_CONSUMER_ID));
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

	@SwaggerFullfoerDokumentfilopplasting
	@PostMapping("/{dokumentfilId}/fullfoer")
	public ResponseEntity<FullfoerDokumentfilopplastingResponse> fullfoerDokumentfilopplasting(
			@Parameter(description = "Dokumentfilens UUID fra initierDokumentfilopplasting", example = "01a086a4-7cfa-7f7f-a19a-1339a4028587", required = true,
					schema = @Schema(type = "string", format = "uuid"))
			@PathVariable UUID dokumentfilId) {
		createAndSetUsername(MDC.get(MDC_USER_ID), MDC.get(MDC_CONSUMER_ID));
		log.info("fullfoerDokumentfilopplasting har mottatt kall for dokumentfilId={}", dokumentfilId);
		FullfoerDokumentfilopplastingResult result = fullfoerDokumentfilopplastingService.fullfoerDokumentfilopplasting(dokumentfilId);
		switch (result.utfall()) {
			case TEKNISK_RETRY ->
					log.info("fullfoerDokumentfilopplasting mottok et nettverk-retry for dokumentfilId={}, tilstand={}", dokumentfilId, result.tilstand());
			case LASTET_OPP ->
					log.info("fullfoerDokumentfilopplasting har markert dokumentfilId={} som lastet opp", dokumentfilId);
		}
		return ResponseEntity.ok(FullfoerDokumentfilopplastingResponse.fra(result));
	}

	@ExceptionHandler({MethodArgumentTypeMismatchException.class,
			DokumentfilopplastingIkkeFunnetException.class,
			DokumentfilIkkeLastetOppException.class})
	public ResponseEntity<Object> handleFullfoerDokumentfilopplastingException(Exception exception,
																			HttpServletRequest request,
																			WebRequest webRequest) throws Exception {
		if (!erFullfoerDokumentfilopplasting(request)) {
			if (exception instanceof MethodArgumentTypeMismatchException) {
				return applicationServletExceptionHandler.handleException(exception, webRequest);
			}
			throw exception;
		}

		HttpStatus status = switch (exception) {
			case MethodArgumentTypeMismatchException _ -> HttpStatus.BAD_REQUEST;
			case DokumentfilopplastingIkkeFunnetException _ -> HttpStatus.NOT_FOUND;
			case DokumentfilIkkeLastetOppException _ -> HttpStatus.CONFLICT;
			default -> throw exception;
		};
		String detail = exception instanceof MethodArgumentTypeMismatchException
				? "dokumentfilId i path må være en gyldig UUID"
				: exception.getMessage();
		log.warn("fullfoerDokumentfilopplasting avvist med status={}, exception={}", status.value(), exception.getClass().getSimpleName(), exception);
		return problemResponse(status, detail, request);
	}

	private static boolean erFullfoerDokumentfilopplasting(HttpServletRequest request) {
		return request.getAttribute(BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod handlerMethod
				&& handlerMethod.getMethod().getName().equals("fullfoerDokumentfilopplasting");
	}

	private static ResponseEntity<Object> problemResponse(HttpStatus status, String detail, HttpServletRequest request) {
		var problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
		problemDetail.setType(URI.create("about:blank"));
		var body = new ApplicationProblemDetail(problemDetail, URI.create(request.getRequestURI()));
		return ResponseEntity.status(status)
				.contentType(APPLICATION_PROBLEM_JSON)
				.body(body);
	}

}
