package no.nav.dokarkiv.journalpost.v1.swagger;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Operation(
	summary = "Sladd et dokument",
	operationId = "sladdDokument",
	description = """
		Lagrer eller erstatter den sladdede varianten (`SLADDET`) med en opplastet PDF.
		Dokumentinfo må være skjermet før hvert kall. Alle filvarianter unntatt `SLADDET` får skjermingshjemmelen fra dokumentinfo,
		også varianter som allerede er skjermet. Deretter fjernes skjermingen på dokumentinfo og eventuell skjerming på tilknyttede journalposter.
		"""
)
@ApiResponses(value = {
	@ApiResponse(responseCode = "204", description = "Dokumentet ble sladdet", content = @Content),
	@ApiResponse(responseCode = "400", description = "Ugyldig forespørsel, for eksempel tom fil eller uskjermet dokumentinfo", content = @Content),
	@ApiResponse(responseCode = "401", description = "Konsument har ikke tilgang til å kalle tjenesten.", content = @Content),
	@ApiResponse(responseCode = "403", description = "Konsument har ikke tilgang til å kalle tjenesten", content = @Content),
	@ApiResponse(responseCode = "404", description = "Dokumentet finnes ikke eller er utilgjengelig", content = @Content),
	@ApiResponse(responseCode = "415", description = "Forespørselen må ha innholdstypen application/pdf", content = @Content),
	@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
})
public @interface SwaggerSladdDokument {
}
