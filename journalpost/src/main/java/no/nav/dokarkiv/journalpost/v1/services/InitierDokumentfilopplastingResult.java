package no.nav.dokarkiv.journalpost.v1.services;

import no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand;
import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.journalpost.v1.api.dokumentfil.DokumentfilTilstand;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.UUID;

public record InitierDokumentfilopplastingResult(Utfall utfall,
												 UUID dokumentfilId,
												 String eksternDokumentReferanseId,
												 String mediaType,
												 byte[] crc32c,
												 long stoerrelse,
												 DokumentfilTilstand tilstand,
												 LocalDateTime datoOpprettet,
												 LocalDateTime datoSistEndret,
												 URI opplastingUrl,
												 LocalDateTime opplastingUtloeper) {

	public static InitierDokumentfilopplastingResult fra(Utfall utfall, Dokumentfilopplasting opplasting) {
		return new InitierDokumentfilopplastingResult(
				utfall,
				opplasting.getDokumentfilId(),
				opplasting.getEksternDokumentReferanseId(),
				opplasting.getMediaType(),
				opplasting.getCrc32cSjekksum(),
				opplasting.getAntallBytes(),
				fra(opplasting.getTilstand()),
				opplasting.getDatoOpprettet(),
				opplasting.getDatoEndret(),
				URI.create(opplasting.getOpplastingUrl()),
				opplasting.getDatoKlientLease());
	}

	public enum Utfall {
		TEKNISK_RETRY,
		SIGNERT_URL_PRODUSERT
	}

	static DokumentfilTilstand fra(DokumentfilopplastingTilstand dokumentfilopplastingTilstand) {
		return switch (dokumentfilopplastingTilstand) {
			case UNDER_OPPLASTING -> DokumentfilTilstand.UNDER_OPPLASTING;
			case LASTET_OPP -> DokumentfilTilstand.LASTET_OPP;
			case ARKIVERES -> DokumentfilTilstand.ARKIVERES;
			case ARKIVERT -> DokumentfilTilstand.ARKIVERT;
			case FEILET -> DokumentfilTilstand.FEILET;
		};
	}
}
