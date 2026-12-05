package no.nav.dokarkiv.journalpost.v1.services;

import com.github.f4b6a3.uuid.UuidCreator;
import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.core.exceptions.DokumentfilAlleredeBruktException;
import no.nav.dokarkiv.core.exceptions.DokumentfilUliktInnholdException;
import no.nav.dokarkiv.core.exceptions.DokumentfilUnderOpplastingException;
import no.nav.dokarkiv.core.exceptions.DokumentfilopplastingIkkeFunnetException;
import no.nav.dokarkiv.core.exceptions.InputValideringFeiletException;
import no.nav.dokarkiv.core.repository.DokumentfilopplastingRepository;
import no.nav.dokarkiv.journalpost.v1.validators.Crc32cContentDigest;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static java.lang.String.format;
import static no.nav.dokarkiv.core.MDCConstants.MDC_CONSUMER_ID;
import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.LASTET_OPP;

@Slf4j
@Component
public class DokumentfilopplastingService {

	private final DokumentfilopplastingRepository dokumentfilopplastingRepository;
	private final Clock clock;

	public DokumentfilopplastingService(DokumentfilopplastingRepository dokumentfilopplastingRepository,
										Clock clock) {
		this.dokumentfilopplastingRepository = dokumentfilopplastingRepository;
		this.clock = clock;
	}

	/// Slår opp eksternDokumentReferanseId og håndterer idempotens:
	///
	///  - Finnes ikke fra før: oppretter og lagrer en ny [Dokumentfilopplasting] med tilstand UNDER_OPPLASTING.
	///  - Finnes fra før med annet crc32cSjekksum: kaster [DokumentfilUliktInnholdException] (422).
	///  - Finnes fra før med samme crc32cSjekksum og tilstand UNDER_OPPLASTING: kaster [DokumentfilUnderOpplastingException] (409).
	///  - Finnes fra før: returnerer den eksisterende
	///
	@Transactional
	public Dokumentfilopplasting behandleIdempotensOgOpprett(String eksternDokumentReferanseId, String mediaType, Crc32cContentDigest crc32cContentDigest) {
		if (!dokumentfilopplastingRepository.existsByEksternDokumentReferanseId(eksternDokumentReferanseId)) {
			return opprettNyOpplasting(eksternDokumentReferanseId, mediaType, crc32cContentDigest);
		}
		Dokumentfilopplasting eksisterende = dokumentfilopplastingRepository.findByEksternDokumentReferanseId(eksternDokumentReferanseId);
		if (!eksisterende.harSammeCrc32cSjekksum(crc32cContentDigest.crc32c())) {
			throw new DokumentfilUliktInnholdException(format(
					"Idempotency-Key=%s er allerede brukt for opplasting av et dokument med et annet innhold crc32c=%s",
					eksternDokumentReferanseId,
					Base64.getEncoder().encodeToString(eksisterende.getCrc32cSjekksum())));
		}

		if (eksisterende.erUnderOpplasting()) {
			throw dokumentfilUnderOpplastingException(eksternDokumentReferanseId);
		}
		return eksisterende;
	}

	@Transactional(readOnly = true)
	public Dokumentfilopplasting hentOpplasting(UUID dokumentfilId) {
		return dokumentfilopplastingRepository.findById(dokumentfilId)
				.orElseThrow(() -> new DokumentfilopplastingIkkeFunnetException(
						"dokumentfilId=%s finnes ikke i databasen".formatted(dokumentfilId)));
	}

	@Transactional
	public Dokumentfilopplasting fullfoerDirekteOpplasting(UUID dokumentfilId, LocalDateTime dokumentfilDatoLastetOpp) {
		Dokumentfilopplasting dokumentfilopplasting = hentOpplasting(dokumentfilId);
		dokumentfilopplasting.fullfoerDirekteOpplasting(dokumentfilDatoLastetOpp, MDC.get(MDC_CONSUMER_ID));
		return dokumentfilopplasting;
	}

	@Transactional(readOnly = true)
	public Map<UUID, Dokumentfilopplasting> hentTilstander(Collection<UUID> dokumentfilIder) {
		return dokumentfilopplastingRepository.findAllByDokumentfilIdIn(dokumentfilIder).stream()
				.collect(Collectors.toMap(Dokumentfilopplasting::getDokumentfilId, Function.identity()));
	}

	/// Markerer dokumentfilene med tilstand ARKIVERES. Skal kalles i samme transaksjon som oppretter journalposten.
	///
	/// Sjekker tilstand på nytt i tilfelle den er endret siden validering. Samtidige oppdateringer stoppes av `@Version`.
	///
	/// @throws DokumentfilAlleredeBruktException hvis en eller flere dokumentfiler allerede er brukt av en journalpost.
	/// @throws InputValideringFeiletException    hvis en eller flere dokumentfiler ikke finnes eller ikke har tilstand LASTET_OPP.
	@Transactional
	public Map<UUID, Dokumentfilopplasting> markerArkiveres(Collection<UUID> dokumentfilIder) {
		Map<UUID, Dokumentfilopplasting> opplastinger = dokumentfilopplastingRepository.findAllByDokumentfilIdIn(dokumentfilIder)
				.stream().collect(Collectors.toMap(Dokumentfilopplasting::getDokumentfilId, Function.identity()));

		validerDokumentfilIdAlleredeBrukt(dokumentfilIder, opplastinger);

		String endretKildeNavn = MDC.get(MDC_CONSUMER_ID);
		opplastinger.values().forEach(dokumentfilopplasting -> dokumentfilopplasting.markerArkiveres(endretKildeNavn));
		return opplastinger;
	}

	private static void validerDokumentfilIdAlleredeBrukt(Collection<UUID> dokumentfilIder, Map<UUID, Dokumentfilopplasting> opplastinger) {
		String ugyldige = dokumentfilIder.stream()
				.sorted()
				.filter(dokumentfilId -> eksistererIkkeEllerIkkeLastetOpp(dokumentfilId, opplastinger))
				.map(dokumentfilId -> {
					if (opplastinger.containsKey(dokumentfilId)) {
						return "%s (har tilstand=%s, forventet %s)".formatted(dokumentfilId, opplastinger.get(dokumentfilId).getTilstand(), LASTET_OPP);
					} else {
						return "%s (finnes ikke)".formatted(dokumentfilId);
					}
				})
				.collect(Collectors.joining(", "));
		if (!ugyldige.isEmpty()) {
			String feilmelding = format("Ugyldige dokumentfilId: %s", ugyldige);
			boolean alleredeBrukt = opplastinger.values().stream()
					.anyMatch(Dokumentfilopplasting::erBruktAvJournalpost);
			throw alleredeBrukt ? new DokumentfilAlleredeBruktException(feilmelding) : new InputValideringFeiletException(feilmelding);
		}
	}

	private static boolean eksistererIkkeEllerIkkeLastetOpp(UUID dokumentfilId, Map<UUID, Dokumentfilopplasting> opplastinger) {
		return !opplastinger.containsKey(dokumentfilId) || !opplastinger.get(dokumentfilId).erLastetOpp();
	}

	static DokumentfilUnderOpplastingException dokumentfilUnderOpplastingException(String eksternDokumentReferanseId) {
		return new DokumentfilUnderOpplastingException(format(
				"Idempotency-Key=%s brukes allerede av en opplasting som pågår", eksternDokumentReferanseId));
	}

	private Dokumentfilopplasting opprettNyOpplasting(String eksternDokumentReferanseId, String mediaType, Crc32cContentDigest crc32cContentDigest) {
		LocalDateTime naa = LocalDateTime.now(clock);
		Dokumentfilopplasting dokumentfilopplasting = new Dokumentfilopplasting(
				UuidCreator.getTimeOrderedEpoch(),
				eksternDokumentReferanseId,
				mediaType,
				crc32cContentDigest.crc32c(),
				MDC.get(MDC_CONSUMER_ID),
				naa.plusMinutes(2));
		return dokumentfilopplastingRepository.persist(dokumentfilopplasting);
	}

	@Transactional
	public Dokumentfilopplasting ferdigstillOpplasting(UUID dokumentfilId, long antallBytes, byte[] sha256Sjekksum) {
		Dokumentfilopplasting dokumentfilopplasting = dokumentfilopplastingRepository.findById(dokumentfilId)
				.orElseThrow();
		dokumentfilopplasting.markerLastetOpp(antallBytes,
				sha256Sjekksum,
				LocalDateTime.now(clock),
				MDC.get(MDC_CONSUMER_ID));
		return dokumentfilopplasting;
	}
}
