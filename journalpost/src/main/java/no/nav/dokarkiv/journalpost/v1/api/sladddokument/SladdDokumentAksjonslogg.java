package no.nav.dokarkiv.journalpost.v1.api.sladddokument;

import no.nav.dokarkiv.core.aksjonslogg.AksjonsLoggService;
import no.nav.dokarkiv.core.aksjonslogg.AksjonsLoggTO;
import no.nav.dokarkiv.core.aksjonslogg.ArkivElementEndringTO;
import no.nav.dokarkiv.core.domain.codes.AksjonsTypeCode;
import no.nav.dokarkiv.core.domain.codes.SkjermingTypeCode;
import no.nav.dokarkiv.core.domain.entities.JournalpostDokumentInfoRelasjon;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.DOKUMENT_INFO_SKJERMING_TYPE;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.FILDETALJER_FILUUID;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.FILDETALJER_VARIANTFORMAT;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.JOURNALPOST_SKJERMING_TYPE;
import static no.nav.dokarkiv.core.domain.codes.VariantFormatCode.SLADDET;
import static no.nav.dokarkiv.core.util.ConverterUtils.enumToString;

@Component
class SladdDokumentAksjonslogg {

	private final AksjonsLoggService aksjonsLoggService;

	SladdDokumentAksjonslogg(AksjonsLoggService aksjonsLoggService) {
		this.aksjonsLoggService = aksjonsLoggService;
	}

	void loggSladdDokument(List<JournalpostDokumentInfoRelasjon> relasjoner, long dokumentInfoId, SkjermingTypeCode skjermingType,
	                       String sladdetFilUuid, List<ArkivElementEndringTO> variantendringer, boolean alleredeSladdet) {
		List<ArkivElementEndringTO> endringer = new ArrayList<>();
		endringer.add(ArkivElementEndringTO.arkivElementEndringNew(FILDETALJER_FILUUID, sladdetFilUuid));
		endringer.add(ArkivElementEndringTO.arkivElementEndringNew(FILDETALJER_VARIANTFORMAT, SLADDET.name()));
		endringer.addAll(variantendringer);

		relasjoner.stream()
			.map(JournalpostDokumentInfoRelasjon::getJournalpostId)
			.distinct()
			.forEach(journalpostId -> {
				if (alleredeSladdet && !variantendringer.isEmpty()) {
					loggVariantendringer(journalpostId, dokumentInfoId, skjermingType, AksjonsTypeCode.ENDRE_SKJERMING, variantendringer);
				}
				loggVariantendringer(journalpostId, dokumentInfoId, skjermingType, AksjonsTypeCode.SLADD_DOKUMENT, endringer);
			});
	}

	void loggOpphevSladdDokument(List<JournalpostDokumentInfoRelasjon> relasjoner, long dokumentInfoId, SkjermingTypeCode skjermingType,
	                            String sladdetFilUuid, List<ArkivElementEndringTO> variantendringer) {
		List<ArkivElementEndringTO> endringer = new ArrayList<>(variantendringer);
		endringer.add(ArkivElementEndringTO.builder()
			.arkivElement(FILDETALJER_FILUUID)
			.fraVerdi(sladdetFilUuid)
			.tilVerdi(null)
			.build());
		endringer.add(ArkivElementEndringTO.builder()
			.arkivElement(FILDETALJER_VARIANTFORMAT)
			.fraVerdi(SLADDET.name())
			.tilVerdi(null)
			.build());

		relasjoner.stream()
			.map(JournalpostDokumentInfoRelasjon::getJournalpostId)
			.distinct()
			.forEach(journalpostId -> loggVariantendringer(journalpostId, dokumentInfoId, skjermingType, AksjonsTypeCode.SLADD_DOKUMENT, endringer));
	}

	void loggDokumentInfoSkjerming(long dokumentInfoId, SkjermingTypeCode fra, SkjermingTypeCode til) {
		aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
			.dokumentInfoId(dokumentInfoId)
			.hjemmel(enumToString(til != null ? til : fra))
			.aksjon(AksjonsTypeCode.ENDRE_SKJERMING)
			.build(), List.of(skjermingsendring(DOKUMENT_INFO_SKJERMING_TYPE, fra, til)));
	}

	void loggJournalpostSkjerming(long journalpostId, SkjermingTypeCode fra, SkjermingTypeCode til) {
		aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
			.journalpostId(journalpostId)
			.hjemmel(null)
			.aksjon(AksjonsTypeCode.ENDRE_SKJERMING)
			.build(), List.of(skjermingsendring(JOURNALPOST_SKJERMING_TYPE, fra, til)));
	}

	private void loggVariantendringer(long journalpostId, long dokumentInfoId, SkjermingTypeCode skjermingType,
	                                  AksjonsTypeCode aksjon, List<ArkivElementEndringTO> endringer) {
		aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
			.journalpostId(journalpostId)
			.dokumentInfoId(dokumentInfoId)
			.hjemmel(enumToString(skjermingType))
			.aksjon(aksjon)
			.build(), endringer);
	}

	private static ArkivElementEndringTO skjermingsendring(String arkivElement, SkjermingTypeCode fra, SkjermingTypeCode til) {
		return ArkivElementEndringTO.builder()
			.arkivElement(arkivElement)
			.fraVerdi(enumToString(fra))
			.tilVerdi(enumToString(til))
			.build();
	}
}
