package no.nav.dokarkiv.journalpost.v1.services;

import com.github.f4b6a3.uuid.UuidCreator;
import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.core.exceptions.DokarkivTechnicalException;
import no.nav.dokarkiv.core.exceptions.DokumentfilAnnenTilstandException;
import no.nav.dokarkiv.core.exceptions.DokumentfilUliktInnholdException;
import no.nav.dokarkiv.core.exceptions.InitierDokumentfilAnnenTjenesteException;
import no.nav.dokarkiv.core.repository.DokumentfilopplastingRepository;
import no.nav.dokarkiv.core.storage.BucketStorageOperations;
import no.nav.dokarkiv.core.storage.SignertOpplasting;
import no.nav.dokarkiv.journalpost.v1.validators.InitierDokumentfilopplastingValidator;
import org.jspecify.annotations.NonNull;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static java.lang.String.format;
import static java.time.temporal.ChronoUnit.MILLIS;
import static no.nav.dokarkiv.core.MDCConstants.MDC_CONSUMER_ID;
import static no.nav.dokarkiv.journalpost.v1.services.InitierDokumentfilopplastingResult.Utfall.SIGNERT_URL_PRODUSERT;
import static no.nav.dokarkiv.journalpost.v1.services.InitierDokumentfilopplastingResult.Utfall.TEKNISK_RETRY;
import static no.nav.dokarkiv.journalpost.v1.services.InitierDokumentfilopplastingResult.fra;

@Slf4j
@Component
public class InitierDokumentfilopplastingService {

	private static final long OPPLASTING_LEVETID_SEKUNDER = TimeUnit.HOURS.toSeconds(1);

	private final DokumentfilopplastingRepository dokumentfilopplastingRepository;
	private final BucketStorageOperations dokarkivMellomlagerBucketStorage;
	private final Clock clock;

	public InitierDokumentfilopplastingService(DokumentfilopplastingRepository dokumentfilopplastingRepository,
											   BucketStorageOperations dokarkivMellomlagerBucketStorage,
											   Clock clock) {
		this.dokumentfilopplastingRepository = dokumentfilopplastingRepository;
		this.dokarkivMellomlagerBucketStorage = dokarkivMellomlagerBucketStorage;
		this.clock = clock;
	}

	@Transactional
	public InitierDokumentfilopplastingResult initierDokumentfilopplasting(InitierDokumentfilopplastingValidator.ValidertInitierDokumentfilopplastingRequest request) {
		if (dokumentfilopplastingRepository.existsByEksternDokumentReferanseId(request.idempotencyKey())) {
			Dokumentfilopplasting eksisterende = dokumentfilopplastingRepository.findByEksternDokumentReferanseId(request.idempotencyKey());
			validerEksisterendeDokumentfilopplasting(request, eksisterende);
			return fra(TEKNISK_RETRY, eksisterende);
		}

		UUID dokumentfilId = UuidCreator.getTimeOrderedEpoch();
		try {
			LocalDateTime utloeper = LocalDateTime.now(clock)
					.plusSeconds(OPPLASTING_LEVETID_SEKUNDER)
					.truncatedTo(MILLIS);
			String opplastingUrl = opprettSignertOpplasting(request, dokumentfilId).url().toString();
			Dokumentfilopplasting dokumentfilopplasting = dokumentfilopplastingRepository.persistAndFlush(opprettNyOpplasting(request, dokumentfilId, utloeper, opplastingUrl));
			return fra(SIGNERT_URL_PRODUSERT, dokumentfilopplasting);
		} catch (DataIntegrityViolationException e) {
			throw new DokarkivTechnicalException(format("dokumentfilId=%s er tatt av en annen opplasting", dokumentfilId), e);
		}
	}

	private static @NonNull Dokumentfilopplasting opprettNyOpplasting(InitierDokumentfilopplastingValidator.ValidertInitierDokumentfilopplastingRequest request,
																	  UUID dokumentfilId,
																	  LocalDateTime utloeper,
																	  String opplastingUrl) {
		return new Dokumentfilopplasting(dokumentfilId,
				request.idempotencyKey(),
				request.mediaType(),
				request.crc32c().crc32c(),
				MDC.get(MDC_CONSUMER_ID),
				utloeper,
				opplastingUrl,
				request.stoerrelse());
	}

	private SignertOpplasting opprettSignertOpplasting(InitierDokumentfilopplastingValidator.ValidertInitierDokumentfilopplastingRequest request,
													   UUID dokumentfilId) {
		return dokarkivMellomlagerBucketStorage.signertOpplasting(
				dokumentfilId.toString(),
				request.mediaType(),
				request.crc32c().base64(),
				request.stoerrelse(),
				OPPLASTING_LEVETID_SEKUNDER);
	}

	private static void validerEksisterendeDokumentfilopplasting(
			InitierDokumentfilopplastingValidator.ValidertInitierDokumentfilopplastingRequest request,
			Dokumentfilopplasting eksisterende) {
		if (!eksisterende.harSammeCrc32cSjekksum(request.crc32c().crc32c())) {
			throw new DokumentfilUliktInnholdException(format(
					"Idempotency-Key=%s er allerede brukt for opplasting av et dokument med et annet innhold crc32c=%s",
					request.idempotencyKey(),
					Base64.getEncoder().encodeToString(eksisterende.getCrc32cSjekksum())));
		}
		if (!eksisterende.erUnderOpplasting()) {
			throw new DokumentfilAnnenTilstandException(format(
					"Idempotency-Key=%s er i en annen tilstand og kan ikke initialiseres lenger. tilstand=%s",
					request.idempotencyKey(), eksisterende.getTilstand()));
		}
		if (eksisterende.getOpplastingUrl() == null) {
			throw new InitierDokumentfilAnnenTjenesteException(format("Idempotency-Key=%s er opprettet av en annen tjeneste og kan ikke initialiseres",
					request.idempotencyKey()));
		}
	}

}
