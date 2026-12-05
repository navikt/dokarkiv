package no.nav.dokarkiv.journalpost.v1.services;

import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.DokumentfilTilstand;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.UUID;

public record FullfoerDokumentfilopplastingResult(Utfall utfall,
												UUID dokumentfilId,
												String eksternDokumentReferanseId,
												String mediaType,
												byte[] crc32c,
												@Nullable Long stoerrelse,
												DokumentfilTilstand tilstand,
												LocalDateTime datoOpprettet,
												LocalDateTime datoSistEndret) {

	public static FullfoerDokumentfilopplastingResult fra(Utfall utfall, Dokumentfilopplasting opplasting) {
		return new FullfoerDokumentfilopplastingResult(
				utfall,
				opplasting.getDokumentfilId(),
				opplasting.getEksternDokumentReferanseId(),
				opplasting.getMediaType(),
				opplasting.getCrc32cSjekksum(),
				opplasting.getAntallBytes(),
				InitierDokumentfilopplastingResult.fra(opplasting.getTilstand()),
				opplasting.getDatoOpprettet(),
				opplasting.getDatoEndret());
	}

	public enum Utfall {
		TEKNISK_RETRY,
		LASTET_OPP
	}
}
