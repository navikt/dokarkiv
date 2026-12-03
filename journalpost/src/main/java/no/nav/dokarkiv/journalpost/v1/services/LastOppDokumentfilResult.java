package no.nav.dokarkiv.journalpost.v1.services;

import no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand;
import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.DokumentfilTilstand;

import java.time.LocalDateTime;
import java.util.UUID;

public record LastOppDokumentfilResult(
		Utfall utfall,
		UUID dokumentfilId,
		String eksternDokumentReferanseId,
		String mediaType,
		byte[] crc32c,
		byte[] sha256,
		long stoerrelse,
		DokumentfilTilstand tilstand,
		LocalDateTime datoOpprettet,
		LocalDateTime datoSistEndret
) {
	public static LastOppDokumentfilResult fra(Utfall utfall, Dokumentfilopplasting dokumentfilopplasting) {
		return new LastOppDokumentfilResult(utfall,
				dokumentfilopplasting.getDokumentfilId(),
				dokumentfilopplasting.getEksternDokumentReferanseId(),
				dokumentfilopplasting.getMediaType(),
				dokumentfilopplasting.getCrc32cSjekksum(),
				dokumentfilopplasting.getSha256Sjekksum(),
				dokumentfilopplasting.getAntallBytes(),
				fra(dokumentfilopplasting.getTilstand()),
				dokumentfilopplasting.getDatoOpprettet(),
				dokumentfilopplasting.getDatoEndret());
	}

	public static DokumentfilTilstand fra(DokumentfilopplastingTilstand dokumentfilopplastingTilstand) {
		return switch (dokumentfilopplastingTilstand) {
			case UNDER_OPPLASTING -> DokumentfilTilstand.UNDER_OPPLASTING;
			case LASTET_OPP -> DokumentfilTilstand.LASTET_OPP;
			case ARKIVERES -> DokumentfilTilstand.ARKIVERES;
			case ARKIVERT -> DokumentfilTilstand.ARKIVERT;
			case FEILET -> DokumentfilTilstand.FEILET;
		};
	}

	public enum Utfall {
		TEKNISK_RETRY,
		LASTET_OPP
	}
}
