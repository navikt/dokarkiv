package no.nav.dokarkiv.journalpost.v1.swagger;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import no.nav.dokarkiv.core.exceptions.ApplicationProblemDetail;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.FullfoerDokumentfilopplastingResponse;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Operation(
		summary = "Markerer direkte opplasting av dokumentfil til objektlager som fullført",
		description = """
				Tjenesten bekrefter direkteopplasting til objektlager. Requesten har ingen body.
				
				Klienten må tidligere ha:
				
				* Kalt initierDokumentfilopplasting
				* Lastet opp dokumentet til objektlager med signert PUT-URI
				""",
		operationId = "fullfoerDokumentfilopplasting"
)
@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Dokumentfil er registrert som lastet opp, eller eksisterende metadata returneres ved gjentatte kall",
				content = @Content(mediaType = "application/json",
						schema = @Schema(implementation = FullfoerDokumentfilopplastingResponse.class),
						examples = @ExampleObject(value = """
							{
							  "dokumentfilId": "01a086a4-7cfa-7f7f-a19a-1339a4028587",
							  "eksternDokumentReferanseId": "41ff35f0-dae9-41f8-80b0-4137592c16ca",
							  "mediaType": "application/pdf",
							  "crc32c": "n03x6A==",
							  "stoerrelse": 482133,
							  "tilstand": "LASTET_OPP",
							  "datoOpprettet": "2026-11-03T15:20:00.000",
							  "datoSistEndret": "2026-11-03T15:21:00.000"
							}
							"""))),
		@ApiResponse(responseCode = "400", description = "dokumentfilId i path er ikke en gyldig UUID",
				content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApplicationProblemDetail.class),
						examples = @ExampleObject(value = """
								{
								  "type": "about:blank",
								  "title": "Bad Request",
								  "status": 400,
								  "detail": "dokumentfilId i path må være en gyldig UUID",
								  "instance": "/rest/journalpostapi/v1/dokumentfil/ugyldig/fullfoer",
								  "timestamp": "2026-11-03T15:20:00+01:00",
								  "message": "dokumentfilId i path må være en gyldig UUID",
								  "error": "Bad Request",
								  "path": "/rest/journalpostapi/v1/dokumentfil/ugyldig/fullfoer"
								}
								"""))),
		@ApiResponse(responseCode = "401", description = "Ugyldig token",
				content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApplicationProblemDetail.class))),
		@ApiResponse(responseCode = "403", description = "Token mangler tilgang",
				content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApplicationProblemDetail.class))),
		@ApiResponse(responseCode = "404", description = "dokumentfilId finnes ikke i databasen",
				content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApplicationProblemDetail.class))),
		@ApiResponse(responseCode = "409", description = "Dokumentfilen er under opplasting og finnes ikke i objektlager",
				content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApplicationProblemDetail.class))),
		@ApiResponse(responseCode = "500", description = "Intern teknisk feil ved fullføring av dokumentfilopplasting",
				content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApplicationProblemDetail.class)))
})
public @interface SwaggerFullfoerDokumentfilopplasting {
}
