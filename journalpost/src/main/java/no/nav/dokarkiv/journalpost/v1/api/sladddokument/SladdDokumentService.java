package no.nav.dokarkiv.journalpost.v1.api.sladddokument;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.aksjonslogg.ArkivElementEndringTO;
import no.nav.dokarkiv.core.domain.codes.SkjermingTypeCode;
import no.nav.dokarkiv.core.domain.entities.DokumentInfo;
import no.nav.dokarkiv.core.domain.entities.FilDetaljer;
import no.nav.dokarkiv.core.domain.entities.Journalpost;
import no.nav.dokarkiv.core.domain.entities.JournalpostDokumentInfoRelasjon;
import no.nav.dokarkiv.core.exceptions.DokumentInfoIkkeFunnetException;
import no.nav.dokarkiv.core.exceptions.KanIkkeSladdeDokumentException;
import no.nav.dokarkiv.core.repository.DokumentInfoRepository;
import no.nav.dokarkiv.core.repository.JournalpostDokumentInfoRelasjonRepository;
import no.nav.dokarkiv.core.repository.JournalpostRepository;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static java.util.function.Predicate.not;
import static no.nav.dokarkiv.core.MDCConstants.MDC_CONSUMER_ID;
import static no.nav.dokarkiv.core.MDCConstants.MDC_USER_NAME;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.fildetaljerSkjermingTypeVariant;
import static no.nav.dokarkiv.core.domain.codes.VariantFormatCode.ARKIV;
import static no.nav.dokarkiv.core.domain.codes.VariantFormatCode.SLADDET;
import static no.nav.dokarkiv.core.util.ConverterUtils.enumToString;

@Slf4j
@Service
public class SladdDokumentService {

	private final DokumentInfoRepository dokumentInfoRepository;
	private final JournalpostDokumentInfoRelasjonRepository journalpostDokumentInfoRelasjonRepository;
	private final JournalpostRepository journalpostRepository;
	private final SladdDokumentAksjonslogg sladdDokumentAksjonslogg;
	private final SladdetVariantService sladdetVariantService;

	SladdDokumentService(DokumentInfoRepository dokumentInfoRepository,
	                     JournalpostDokumentInfoRelasjonRepository journalpostDokumentInfoRelasjonRepository,
	                     JournalpostRepository journalpostRepository,
	                     SladdDokumentAksjonslogg sladdDokumentAksjonslogg,
	                     SladdetVariantService sladdetVariantService) {
		this.dokumentInfoRepository = dokumentInfoRepository;
		this.journalpostDokumentInfoRelasjonRepository = journalpostDokumentInfoRelasjonRepository;
		this.journalpostRepository = journalpostRepository;
		this.sladdDokumentAksjonslogg = sladdDokumentAksjonslogg;
		this.sladdetVariantService = sladdetVariantService;
	}

	@Transactional
	public void sladdDokument(long dokumentInfoId, byte[] fil) {
		DokumentInfo dokumentInfo = dokumentInfoRepository.findById(dokumentInfoId)
			.orElseThrow(() -> new DokumentInfoIkkeFunnetException(dokumentInfoId));

		if (!dokumentInfo.isSkjermet()) {
			throw new KanIkkeSladdeDokumentException(
					"Kan ikke sladde dokument med dokumentInfoId=%d som ikke er skjermet".formatted(dokumentInfoId));
		}

		List<JournalpostDokumentInfoRelasjon> relasjoner = journalpostDokumentInfoRelasjonRepository.findAllByDokumentInfoDokumentInfoId(dokumentInfoId);

		SkjermingTypeCode skjermingType = dokumentInfo.getSkjermingType();
		SladdetVariantService.Resultat resultat = sladdetVariantService.opprettEllerOppdater(dokumentInfo, fil);

		List<ArkivElementEndringTO> variantendringer = oppdaterSkjermingForIkkeSladdedeVarianter(dokumentInfo, skjermingType);

		sladdDokumentAksjonslogg.loggSladdDokument(relasjoner, dokumentInfoId, skjermingType, resultat.filUuid(), variantendringer, resultat.alleredeSladdet());

		fjernSkjermingForDokumentInfo(dokumentInfo);
		fjernSkjermingForJournalposter(relasjoner);

		log.info("sladdDokument har sladdet dokument med dokumentInfoId={} med skjermingType={}", dokumentInfoId, skjermingType);
	}

	@Transactional
	public void opphevSladdDokument(long dokumentInfoId) {
		DokumentInfo dokumentInfo = dokumentInfoRepository.findById(dokumentInfoId)
			.orElseThrow(() -> new DokumentInfoIkkeFunnetException(dokumentInfoId));

		List<JournalpostDokumentInfoRelasjon> relasjoner = journalpostDokumentInfoRelasjonRepository.findAllByDokumentInfoDokumentInfoId(dokumentInfoId);

		FilDetaljer variant = dokumentInfo.findFilDetaljerByVariantFormatAdmin(SLADDET)
			.orElseThrow(() -> new KanIkkeSladdeDokumentException(
				"Kan ikke oppheve sladding for dokument med dokumentInfoId=%d som ikke er sladdet".formatted(dokumentInfoId)));

		SkjermingTypeCode skjermingType = finnSkjermingstypeForOppheving(dokumentInfo);
		List<ArkivElementEndringTO> variantendringer = fjernSkjermingForIkkeSladdedeVarianter(dokumentInfo);
		sladdetVariantService.slett(dokumentInfo, variant);

		sladdDokumentAksjonslogg.loggOpphevSladdDokument(relasjoner, dokumentInfoId, skjermingType, variant.getFilUuid(), variantendringer);

		gjenopprettSkjermingForDokumentInfo(dokumentInfo, skjermingType);
		gjenopprettSkjermingForJournalposter(relasjoner, skjermingType);

		log.info("opphevSladdDokument har fjernet sladding fra dokument med dokumentInfoId={}", dokumentInfoId);
	}

	private static SkjermingTypeCode finnSkjermingstypeForOppheving(DokumentInfo dokumentInfo) {
		if (dokumentInfo.isSkjermet()) {
			return dokumentInfo.getSkjermingType();
		}

		Optional<SkjermingTypeCode> arkivSkjerming = dokumentInfo.findFilDetaljerByVariantFormatAdmin(ARKIV)
			.map(FilDetaljer::getSkjermingType);

		// Ved flere hjemler velger vi bevisst den første vi finner, istedet for å avvise opphevingen.
		return arkivSkjerming.orElseGet(() -> dokumentInfo.findAllFilDetaljerExceptSladdet()
				.filter(FilDetaljer::isSkjermet)
				.map(FilDetaljer::getSkjermingType)
				.findFirst()
				.orElseThrow(() -> new KanIkkeSladdeDokumentException(
						"Kan ikke oppheve sladding for dokument med dokumentInfoId=%d uten skjermingshjemmel".formatted(dokumentInfo.getDokumentInfoId()))));
	}

	private static List<ArkivElementEndringTO> oppdaterSkjermingForIkkeSladdedeVarianter(DokumentInfo dokumentInfo, SkjermingTypeCode skjermingType) {
		String endretKildeNavn = MDC.get(MDC_CONSUMER_ID);
		List<ArkivElementEndringTO> endringer = new ArrayList<>();

		dokumentInfo.findAllFilDetaljerExceptSladdet()
				.filter(variant -> variant.getSkjermingType() != skjermingType)
				.forEach(variant -> {
					endringer.add(ArkivElementEndringTO.builder()
							.arkivElement(fildetaljerSkjermingTypeVariant(variant.getVariantFormat()))
							.fraVerdi(enumToString(variant.getSkjermingType()))
							.tilVerdi(enumToString(skjermingType))
							.build());
					variant.setSkjermingType(skjermingType, endretKildeNavn);
				});

		return endringer;
	}

	private static List<ArkivElementEndringTO> fjernSkjermingForIkkeSladdedeVarianter(DokumentInfo dokumentInfo) {
		return oppdaterSkjermingForIkkeSladdedeVarianter(dokumentInfo, null);
	}

	private void fjernSkjermingForDokumentInfo(DokumentInfo dokumentInfo) {
		sladdDokumentAksjonslogg.loggDokumentInfoSkjerming(dokumentInfo.getDokumentInfoId(), dokumentInfo.getSkjermingType(), null);
		dokumentInfo.setSkjermingType(null);
		dokumentInfo.setEndretKildeNavn(MDC.get(MDC_CONSUMER_ID));
	}

	private void fjernSkjermingForJournalposter(List<JournalpostDokumentInfoRelasjon> relasjoner) {
		finnTilknyttedeJournalposter(relasjoner)
			.filter(Journalpost::isSkjermet)
			.forEach(journalpost -> {
				sladdDokumentAksjonslogg.loggJournalpostSkjerming(journalpost.getJournalpostId(), journalpost.getSkjermingType(), null);
				journalpost.setSkjermingType(null, MDC.get(MDC_CONSUMER_ID), MDC.get(MDC_USER_NAME));
			});
	}

	private void gjenopprettSkjermingForDokumentInfo(DokumentInfo dokumentInfo, SkjermingTypeCode skjermingType) {
		if (dokumentInfo.getSkjermingType() == skjermingType) {
			return;
		}

		sladdDokumentAksjonslogg.loggDokumentInfoSkjerming(dokumentInfo.getDokumentInfoId(), null, skjermingType);
		dokumentInfo.setSkjermingType(skjermingType);
		dokumentInfo.setEndretKildeNavn(MDC.get(MDC_CONSUMER_ID));
	}

	private void gjenopprettSkjermingForJournalposter(List<JournalpostDokumentInfoRelasjon> relasjoner, SkjermingTypeCode skjermingType) {
		if (skjermingType == null) {
			return;
		}

		finnTilknyttedeJournalposter(relasjoner)
			.filter(not(Journalpost::isSkjermet))
			.filter(SladdDokumentService::journalpostHarKunSkjermedeRelasjoner)
			.forEach(journalpost -> {
				sladdDokumentAksjonslogg.loggJournalpostSkjerming(journalpost.getJournalpostId(), null, skjermingType);
				journalpost.setSkjermingType(skjermingType, MDC.get(MDC_CONSUMER_ID), MDC.get(MDC_USER_NAME));
			});
	}

	private Stream<Journalpost> finnTilknyttedeJournalposter(List<JournalpostDokumentInfoRelasjon> relasjoner) {
		return relasjoner.stream()
			.map(JournalpostDokumentInfoRelasjon::getJournalpostId)
			.distinct()
			.map(journalpostRepository::fetchByIdWithJournalpostDokumentInfoRelasjoner)
			.flatMap(Optional::stream);
	}

	private static boolean journalpostHarKunSkjermedeRelasjoner(Journalpost journalpost) {
		return journalpost.getJournalpostDokumentInfoRelasjonerAdmin().stream()
			.map(JournalpostDokumentInfoRelasjon::getDokumentInfo)
			.allMatch(DokumentInfo::isSkjermet);
	}

}
