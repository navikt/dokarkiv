package no.nav.dokarkiv.journalpost.v1.api.sladddokument;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.MDCConstants;
import no.nav.dokarkiv.core.aksjonslogg.AksjonsLoggService;
import no.nav.dokarkiv.core.aksjonslogg.AksjonsLoggTO;
import no.nav.dokarkiv.core.aksjonslogg.ArkivElementEndringTO;
import no.nav.dokarkiv.core.domain.codes.AksjonsTypeCode;
import no.nav.dokarkiv.core.domain.codes.FilTypeCode;
import no.nav.dokarkiv.core.domain.codes.SkjermingTypeCode;
import no.nav.dokarkiv.core.domain.entities.DokumentFil;
import no.nav.dokarkiv.core.domain.entities.DokumentInfo;
import no.nav.dokarkiv.core.domain.entities.FilDetaljer;
import no.nav.dokarkiv.core.domain.entities.Journalpost;
import no.nav.dokarkiv.core.domain.entities.JournalpostDokumentInfoRelasjon;
import no.nav.dokarkiv.core.exceptions.DokumentInfoIkkeFunnetException;
import no.nav.dokarkiv.core.exceptions.KanIkkeSladdeDokumentException;
import no.nav.dokarkiv.core.repository.DokumentFilRepository;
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
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.DOKUMENT_INFO_SKJERMING_TYPE;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.FILDETALJER_FILUUID;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.FILDETALJER_VARIANTFORMAT;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.JOURNALPOST_SKJERMING_TYPE;
import static no.nav.dokarkiv.core.aksjonslogg.ArkivElementConstants.fildetaljerSkjermingTypeVariant;
import static no.nav.dokarkiv.core.domain.codes.VariantFormatCode.ARKIV;
import static no.nav.dokarkiv.core.domain.codes.VariantFormatCode.SLADDET;
import static no.nav.dokarkiv.core.util.ConverterUtils.enumToString;

@Slf4j
@Service
public class SladdDokumentService {

	private final DokumentInfoRepository dokumentInfoRepository;
	private final DokumentFilRepository dokumentFilRepository;
	private final JournalpostDokumentInfoRelasjonRepository journalpostDokumentInfoRelasjonRepository;
	private final JournalpostRepository journalpostRepository;
	private final AksjonsLoggService aksjonsLoggService;
	private final EntityManager entityManager;

	public SladdDokumentService(DokumentInfoRepository dokumentInfoRepository,
	                            DokumentFilRepository dokumentFilRepository,
	                            JournalpostDokumentInfoRelasjonRepository journalpostDokumentInfoRelasjonRepository,
	                            JournalpostRepository journalpostRepository,
	                            AksjonsLoggService aksjonsLoggService,
	                            EntityManager entityManager) {
		this.dokumentInfoRepository = dokumentInfoRepository;
		this.dokumentFilRepository = dokumentFilRepository;
		this.journalpostDokumentInfoRelasjonRepository = journalpostDokumentInfoRelasjonRepository;
		this.journalpostRepository = journalpostRepository;
		this.aksjonsLoggService = aksjonsLoggService;
		this.entityManager = entityManager;
	}

	@Transactional
	public void sladdDokument(long dokumentInfoId, byte[] fil) {
		DokumentInfo dokumentInfo = dokumentInfoRepository.findById(dokumentInfoId)
			.orElseThrow(() -> new DokumentInfoIkkeFunnetException(dokumentInfoId));

		List<JournalpostDokumentInfoRelasjon> relasjoner = journalpostDokumentInfoRelasjonRepository.findAllByDokumentInfoDokumentInfoId(dokumentInfoId);
		if (!dokumentInfo.isSkjermet()) {
			throw new KanIkkeSladdeDokumentException(
				"Kan ikke sladde dokument med dokumentInfoId=%d som ikke er skjermet".formatted(dokumentInfoId));
		}

		SkjermingTypeCode skjermingType = dokumentInfo.getSkjermingType();
		Optional<FilDetaljer> eksisterendeSladdetVariant = dokumentInfo.findFilDetaljerByVariantFormatAdmin(SLADDET);
		FilDetaljer sladdetVariant = opprettEllerOppdaterSladdetVariant(fil, eksisterendeSladdetVariant, dokumentInfo);

		List<ArkivElementEndringTO> variantendringer = oppdaterSkjermingForIkkeSladdedeVarianter(dokumentInfo, skjermingType);

		loggSladdDokument(relasjoner, dokumentInfoId, skjermingType, sladdetVariant, variantendringer, eksisterendeSladdetVariant.isPresent());

		fjernSkjermingForDokumentInfo(dokumentInfo);
		fjernSkjermingForJournalposter(relasjoner);

		log.info("sladdDokument har sladdet dokument med dokumentInfoId={} med skjermingType={}", dokumentInfoId, skjermingType);
	}

	@Transactional
	public void opphevSladdDokument(long dokumentInfoId) {
		DokumentInfo dokumentInfo = dokumentInfoRepository.findById(dokumentInfoId)
			.orElseThrow(() -> new DokumentInfoIkkeFunnetException(dokumentInfoId));

		List<JournalpostDokumentInfoRelasjon> relasjoner = journalpostDokumentInfoRelasjonRepository.findAllByDokumentInfoDokumentInfoId(dokumentInfoId);

		FilDetaljer sladdetVariant = dokumentInfo.findFilDetaljerByVariantFormatAdmin(SLADDET)
			.orElseThrow(() -> new KanIkkeSladdeDokumentException(
				"Kan ikke oppheve sladding for dokument med dokumentInfoId=%d som ikke er sladdet".formatted(dokumentInfoId)));

		SkjermingTypeCode skjermingType = finnSkjermingstypeForOppheving(dokumentInfo);
		List<ArkivElementEndringTO> variantendringer = fjernSkjermingForIkkeSladdedeVarianter(dokumentInfo);
		slettSladdetVariant(dokumentInfo, sladdetVariant);

		loggOpphevSladdDokument(relasjoner, dokumentInfoId, skjermingType, sladdetVariant.getFilUuid(), variantendringer);

		gjenopprettSkjermingForDokumentInfo(dokumentInfo, skjermingType);
		gjenopprettSkjermingForJournalposter(relasjoner, skjermingType);

		log.info("opphevSladdDokument har fjernet sladding fra dokument med dokumentInfoId={}", dokumentInfoId);
	}

	private static List<ArkivElementEndringTO> fjernSkjermingForIkkeSladdedeVarianter(DokumentInfo dokumentInfo) {
		return oppdaterSkjermingForIkkeSladdedeVarianter(dokumentInfo, null);
	}

	private static SkjermingTypeCode finnSkjermingstypeForOppheving(DokumentInfo dokumentInfo) {
		if (dokumentInfo.isSkjermet()) {
			return dokumentInfo.getSkjermingType();
		}

		Optional<SkjermingTypeCode> arkivSkjerming = dokumentInfo.findFilDetaljerByVariantFormatAdmin(ARKIV)
			.map(FilDetaljer::getSkjermingType);

		// Ved flere hjemler velger vi bevisst den første vi finner, istedet for å avvise opphevingen.
		return arkivSkjerming.orElseGet(() -> ikkeSladdedeVarianter(dokumentInfo)
				.filter(FilDetaljer::isSkjermet)
				.map(FilDetaljer::getSkjermingType)
				.findFirst()
				.orElseThrow(() -> new KanIkkeSladdeDokumentException(
						"Kan ikke oppheve sladding for dokument med dokumentInfoId=%d uten skjermingshjemmel".formatted(dokumentInfo.getDokumentInfoId()))));
	}

	private static List<ArkivElementEndringTO> oppdaterSkjermingForIkkeSladdedeVarianter(DokumentInfo dokumentInfo, SkjermingTypeCode skjermingType) {
		String endretKildeNavn = MDC.get(MDC_CONSUMER_ID);
		List<ArkivElementEndringTO> endringer = new ArrayList<>();

		ikkeSladdedeVarianter(dokumentInfo)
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

	private static Stream<FilDetaljer> ikkeSladdedeVarianter(DokumentInfo dokumentInfo) {
		return dokumentInfo.getFildetaljerListe().stream()
			.filter(variant -> variant.getVariantFormat() != SLADDET);
	}

	private FilDetaljer opprettEllerOppdaterSladdetVariant(byte[] fil, Optional<FilDetaljer> eksisterendeSladdetVariant, DokumentInfo dokumentInfo) {
		return eksisterendeSladdetVariant
				.map(variant -> oppdaterSladdetVariant(variant, fil))
				.orElseGet(() -> opprettSladdetVariant(dokumentInfo, fil));
	}

	private FilDetaljer oppdaterSladdetVariant(FilDetaljer sladdetVariant, byte[] fil) {
		DokumentFil eksisterendeFil = dokumentFilRepository.findByFilUuid(sladdetVariant.getFilUuid());
		String endretKildeNavn = MDC.get(MDC_CONSUMER_ID);

		if (eksisterendeFil != null) {
			eksisterendeFil.setFil(fil);
			sladdetVariant.setFilstorrelse(String.valueOf(fil.length));
			eksisterendeFil.setEndretKildeNavn(endretKildeNavn);
		} else {
			sladdetVariant.setFileContent(fil);
			dokumentFilRepository.persist(sladdetVariant.createDokumentFil());
		}

		sladdetVariant.setEndretKildeNavn(endretKildeNavn);
		return sladdetVariant;
	}

	private FilDetaljer opprettSladdetVariant(DokumentInfo dokumentInfo, byte[] fil) {
		FilDetaljer sladdetVariant = FilDetaljer.builder()
			.filUuid(FilDetaljer.generateUuid())
			.filtype(FilTypeCode.PDF)
			.variantFormat(SLADDET)
			.fileContent(fil)
			.dokumentInfo(dokumentInfo)
			.build();
		sladdetVariant.setOpprettetKildeNavn(MDC.get(MDCConstants.MDC_CONSUMER_ID));

		dokumentInfo.addFilDetaljer(sladdetVariant);
		dokumentFilRepository.persist(sladdetVariant.createDokumentFil());
		return sladdetVariant;
	}

	private void slettSladdetVariant(DokumentInfo dokumentInfo, FilDetaljer sladdetVariant) {
		DokumentFil dokumentFil = dokumentFilRepository.findByFilUuid(sladdetVariant.getFilUuid());
		if (dokumentFil != null) {
			entityManager.remove(dokumentFil);
		}

		dokumentInfo.removeFilDetaljer(sladdetVariant);
		entityManager.remove(sladdetVariant);
	}

	private void fjernSkjermingForDokumentInfo(DokumentInfo dokumentInfo) {
		SkjermingTypeCode skjermingType = dokumentInfo.getSkjermingType();

		aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
			.dokumentInfoId(dokumentInfo.getDokumentInfoId())
			.hjemmel(enumToString(skjermingType))
			.aksjon(AksjonsTypeCode.ENDRE_SKJERMING)
			.build(), List.of(ArkivElementEndringTO.builder()
			.arkivElement(DOKUMENT_INFO_SKJERMING_TYPE)
			.fraVerdi(enumToString(dokumentInfo.getSkjermingType()))
			.tilVerdi(null)
			.build()));
		dokumentInfo.setSkjermingType(null);
		dokumentInfo.setEndretKildeNavn(MDC.get(MDC_CONSUMER_ID));
	}

	private void fjernSkjermingForJournalposter(List<JournalpostDokumentInfoRelasjon> relasjoner) {
		relasjoner.stream()
			.map(JournalpostDokumentInfoRelasjon::getJournalpostId)
			.distinct()
			.map(journalpostRepository::fetchByIdWithJournalpostDokumentInfoRelasjoner)
			.filter(Optional::isPresent)
			.map(Optional::get)
			.filter(Journalpost::isSkjermet)
			.forEach(journalpost -> {
				aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
						.journalpostId(journalpost.getJournalpostId())
						.hjemmel(null)
						.aksjon(AksjonsTypeCode.ENDRE_SKJERMING)
						.build(),
					List.of(ArkivElementEndringTO.builder()
						.arkivElement(JOURNALPOST_SKJERMING_TYPE)
						.fraVerdi(enumToString(journalpost.getSkjermingType()))
						.tilVerdi(null)
						.build()));
				journalpost.setSkjermingType(null, MDC.get(MDC_CONSUMER_ID), MDC.get(MDC_USER_NAME));
			});
	}

	private void loggSladdDokument(List<JournalpostDokumentInfoRelasjon> relasjoner, long dokumentInfoId, SkjermingTypeCode skjermingType, FilDetaljer sladdetVariant, List<ArkivElementEndringTO> variantendringer, boolean alleredeSladdet) {
		List<ArkivElementEndringTO> endringer = new ArrayList<>();
		endringer.add(ArkivElementEndringTO.arkivElementEndringNew(FILDETALJER_FILUUID, sladdetVariant.getFilUuid()));
		endringer.add(ArkivElementEndringTO.arkivElementEndringNew(FILDETALJER_VARIANTFORMAT, SLADDET.name()));
		endringer.addAll(variantendringer);

		relasjoner.stream()
			.map(JournalpostDokumentInfoRelasjon::getJournalpostId)
			.distinct()
			.forEach(journalpostId -> {
				if (alleredeSladdet && !variantendringer.isEmpty()) {
					aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
						.journalpostId(journalpostId)
						.dokumentInfoId(dokumentInfoId)
						.hjemmel(enumToString(skjermingType))
						.aksjon(AksjonsTypeCode.ENDRE_SKJERMING)
						.build(), variantendringer);
				}
				aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
					.journalpostId(journalpostId)
					.dokumentInfoId(dokumentInfoId)
					.hjemmel(enumToString(skjermingType))
					.aksjon(AksjonsTypeCode.SLADD_DOKUMENT)
					.build(), endringer);
			});
	}

	private void loggOpphevSladdDokument(List<JournalpostDokumentInfoRelasjon> relasjoner, long dokumentInfoId, SkjermingTypeCode skjermingType,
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
			.forEach(journalpostId -> {
				aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
					.journalpostId(journalpostId)
					.dokumentInfoId(dokumentInfoId)
					.hjemmel(enumToString(skjermingType))
					.aksjon(AksjonsTypeCode.SLADD_DOKUMENT)
					.build(), endringer);
			});
	}

	private void gjenopprettSkjermingForDokumentInfo(DokumentInfo dokumentInfo, SkjermingTypeCode skjermingType) {
		if (dokumentInfo.getSkjermingType() == skjermingType) {
			return;
		}

		aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
			.dokumentInfoId(dokumentInfo.getDokumentInfoId())
			.hjemmel(enumToString(skjermingType))
			.aksjon(AksjonsTypeCode.ENDRE_SKJERMING)
			.build(), List.of(ArkivElementEndringTO.builder()
			.arkivElement(DOKUMENT_INFO_SKJERMING_TYPE)
			.fraVerdi(null)
			.tilVerdi(enumToString(skjermingType))
			.build()));
		dokumentInfo.setSkjermingType(skjermingType);
		dokumentInfo.setEndretKildeNavn(MDC.get(MDC_CONSUMER_ID));
	}

	private void gjenopprettSkjermingForJournalposter(List<JournalpostDokumentInfoRelasjon> relasjoner, SkjermingTypeCode skjermingType) {
		if (skjermingType == null) {
			return;
		}

		relasjoner.stream()
			.map(JournalpostDokumentInfoRelasjon::getJournalpostId)
			.distinct()
			.map(journalpostRepository::fetchByIdWithJournalpostDokumentInfoRelasjoner)
			.filter(Optional::isPresent)
			.map(Optional::get)
			.filter(not(Journalpost::isSkjermet))
			.filter(SladdDokumentService::journalpostHarKunSkjermedeRelasjoner)
			.forEach(journalpost -> {
				aksjonsLoggService.validateAndSaveAksjonsLogg(AksjonsLoggTO.builder()
						.journalpostId(journalpost.getJournalpostId())
						.hjemmel(null)
						.aksjon(AksjonsTypeCode.ENDRE_SKJERMING)
						.build(),
					List.of(ArkivElementEndringTO.builder()
						.arkivElement(JOURNALPOST_SKJERMING_TYPE)
						.fraVerdi(null)
						.tilVerdi(enumToString(skjermingType))
						.build()));
				journalpost.setSkjermingType(skjermingType, MDC.get(MDC_CONSUMER_ID), MDC.get(MDC_USER_NAME));
			});
	}

	private static boolean journalpostHarKunSkjermedeRelasjoner(Journalpost journalpost) {
		return journalpost.getJournalpostDokumentInfoRelasjonerAdmin().stream()
			.map(JournalpostDokumentInfoRelasjon::getDokumentInfo)
			.allMatch(DokumentInfo::isSkjermet);
	}

}
