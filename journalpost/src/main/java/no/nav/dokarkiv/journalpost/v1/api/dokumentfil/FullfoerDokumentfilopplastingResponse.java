package no.nav.dokarkiv.journalpost.v1.api.dokumentfil;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import no.nav.dokarkiv.journalpost.v1.services.FullfoerDokumentfilopplastingResult;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

@Builder
@Schema(description = "Metadata for en dokumentfil etter fullføring av direkteopplasting")
public record FullfoerDokumentfilopplastingResponse(
		@Schema(description = "UUID v7 for dokumentfilen", example = "01a086a4-7cfa-7f7f-a19a-1339a4028587")
		UUID dokumentfilId,
		@Schema(description = "Idempotency-Key fra initiering av opplastingen", example = "41ff35f0-dae9-41f8-80b0-4137592c16ca")
		String eksternDokumentReferanseId,
		@Schema(description = "Mediatype for dokumentet", example = "application/pdf")
		String mediaType,
		@Schema(description = "Base64-kodet big-endian CRC32C-sjekksum", example = "n03x6A==")
		String crc32c,
		@Schema(description = "Størrelse på dokumentet i antall bytes. Kan være ukjent for eksisterende opplastinger fra andre tjenester.", example = "482133")
		Long stoerrelse,
		@Schema(description = "Tilstand for dokumentopplastingen. Ved gjentatte kall returneres eksisterende tilstand.", example = "LASTET_OPP")
		DokumentfilTilstand tilstand,
		@Schema(description = "Opprettelsestid i Europe/Oslo", example = "2026-11-03T15:20:00.000")
		LocalDateTime datoOpprettet,
		@Schema(description = "Siste endringstid i Europe/Oslo", example = "2026-11-03T15:20:00.000")
		LocalDateTime datoSistEndret
) {

	public static FullfoerDokumentfilopplastingResponse fra(FullfoerDokumentfilopplastingResult result) {
		return FullfoerDokumentfilopplastingResponse.builder()
				.dokumentfilId(result.dokumentfilId())
				.eksternDokumentReferanseId(result.eksternDokumentReferanseId())
				.mediaType(result.mediaType())
				.crc32c(Base64.getEncoder().encodeToString(result.crc32c()))
				.stoerrelse(result.stoerrelse())
				.tilstand(result.tilstand())
				.datoOpprettet(result.datoOpprettet())
				.datoSistEndret(result.datoSistEndret())
				.build();
	}
}