package no.nav.dokarkiv.journalpost.v1.swagger;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import no.nav.dokarkiv.core.exceptions.ApplicationProblemDetail;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.LastOppDokumentfilResponse;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Operation(
		summary = "Last opp en Dokumentfil",
		description = """
				Mottar en dokumentfil og lagrer den frem til den knyttes til en journalpost.
				
				Krever headerne `Content-Type`, `Content-Digest` og `Idempotency-Key`.
				
				`Content-Digest` må være en crc32c-sjekksum av payload på formatet `crc32c=:<base64-kodet crc32c big-endian>:`. \
				Sjekksummen valideres mot innholdet som lagres.
				
				`Idempotency-Key` er fagsystemets egen referanse til dokumentet og brukes for å hindre at samme fil lastes opp flere ganger.
				
				`dokumentfilId` i responsen brukes i stedet for `fysiskDokument` i opprettJournalpost \
				for å peke på dokumentet som er lastet opp med denne tjenesten.
				""",
		operationId = "lastOppDokumentfil"
)
@ApiResponses(value = {
		@ApiResponse(
				responseCode = "201",
				description = "Dokumentet er lastet opp eller teknisk retry der dokumentet allerede er lastet opp.",
				content = @Content(
						mediaType = "application/json",
						schema = @Schema(implementation = LastOppDokumentfilResponse.class)
				)
		),
		@ApiResponse(responseCode = "400", description = "Requesten mangler påkrevde headere, headerne har ugyldig format eller crc32c i `Content-Digest` matcher ikke innholdet i payload.",
				content = @Content(mediaType = "application/json",
						schema = @Schema(implementation = ApplicationProblemDetail.class)
				)
		),
		@ApiResponse(responseCode = "401", description = "Ugyldig token. Denne feilen gis dersom tokenet ikke har riktig format eller er utgått.",
				content = @Content(mediaType = "application/json",
						schema = @Schema(implementation = ApplicationProblemDetail.class)
				)
		),
		@ApiResponse(responseCode = "409", description = "`Idempotency-Key` brukes allerede av en opplasting som pågår.",
				content = @Content(mediaType = "application/json",
						schema = @Schema(implementation = ApplicationProblemDetail.class)
				)),
		@ApiResponse(responseCode = "422", description = "`Idempotency-Key` er allerede brukt for et dokument med et annet innhold.",
				content = @Content(mediaType = "application/json",
						schema = @Schema(implementation = ApplicationProblemDetail.class)
				)
		),
		@ApiResponse(responseCode = "500", description = "Internal server error",
				content = @Content(mediaType = "application/json",
						schema = @Schema(implementation = ApplicationProblemDetail.class)
				)
		)
})
public @interface SwaggerLastOppDokumentfil {
	String TILLATTE_MEDIA_TYPER = "application/pdf, text/xml, application/xml, application/json";
	String DOCS_HEADER_CONTENT_TYPE = "Media typen til dokumentet. Må være en av: " + TILLATTE_MEDIA_TYPER;
	String DOCS_HEADER_CONTENT_DIGEST = "Crc32c digest av payload. Format: crc32c=:<base64-kodet crc32c big-endian>:";
	String DOCS_HEADER_IDEMPOTENCY_KEY = "Fagsystemets referanse. Maks 512 tegn";
}
