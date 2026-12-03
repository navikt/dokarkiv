package no.nav.dokarkiv.journalpost.v1.services;

import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.core.exceptions.DokumentfilAlleredeBruktException;
import no.nav.dokarkiv.core.exceptions.InputValideringFeiletException;
import no.nav.dokarkiv.core.storage.BucketStorageOperations;
import no.nav.dokarkiv.journalpost.v1.api.DokumentVariant;
import no.nav.dokarkiv.journalpost.v1.api.opprettjournalpost.OpprettJournalpostRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static java.lang.String.format;
import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.LASTET_OPP;

/// Validerer at alle `dokumentfilId` i en [OpprettJournalpostRequest] er klare for arkivering:
///
///  - `dokumentfilId` har tilstand LASTET_OPP i [Dokumentfilopplasting].
///  - `dokumentfilId` finnes i dokarkivmellomlager.
///
/// Når valideringen er OK settes hold på objektene i dokarkivmellomlager slik at de ikke kan slettes eller endres før de er arkivert.
/// Sjekk og hold i dokarkivmellomlager er web-kall. Denne klassen skal derfor ikke være `@Transactional`.
@Slf4j
@Service
public class OpprettJournalpostDokumentfilopplastingService {

	private final DokumentfilopplastingService dokumentfilopplastingService;
	private final BucketStorageOperations dokarkivMellomlagerBucketStorage;

	public OpprettJournalpostDokumentfilopplastingService(DokumentfilopplastingService dokumentfilopplastingService,
														  BucketStorageOperations dokarkivMellomlagerBucketStorage) {
		this.dokumentfilopplastingService = dokumentfilopplastingService;
		this.dokarkivMellomlagerBucketStorage = dokarkivMellomlagerBucketStorage;
	}

	/// @throws DokumentfilAlleredeBruktException hvis en eller flere `dokumentfilId` allerede er brukt av en journalpost.
	/// @throws InputValideringFeiletException    hvis en eller flere `dokumentfilId` er ugyldige.
	public Set<UUID> validerDokumentfiler(OpprettJournalpostRequest request) {
		List<UUID> dokumentfilIder = hentDokumentfilIder(request);
		if (dokumentfilIder.isEmpty()) {
			return Set.of();
		}

		validerIngenDuplikater(dokumentfilIder);

		Set<UUID> unikeDokumentfilIder = Set.copyOf(dokumentfilIder);
		validerTilstand(unikeDokumentfilIder);
		validerFinnesIDokarkivMellomlager(unikeDokumentfilIder);
		return unikeDokumentfilIder;
	}

	private static String formatterFeilmelding(Map<UUID, List<String>> feil) {
		return format("Ugyldige dokumentfilId: %s", feil.entrySet().stream()
				.map(entry -> format("%s (%s)", entry.getKey(), String.join("; ", entry.getValue())))
				.collect(Collectors.joining(", ")));
	}

	public void hindreSlettingAvDokumentfiler(Set<UUID> dokumentfilIder) {
		int antallDokumentfiler = dokarkivMellomlagerBucketStorage.holdObjects(dokumentfilIder.stream()
				.map(UUID::toString)
				.toList());

		log.info("Hindrer sletting av {} dokumentfiler i bucket", antallDokumentfiler);
	}

	static List<UUID> hentDokumentfilIder(OpprettJournalpostRequest request) {
		if (request.getDokumenter() == null) {
			return List.of();
		}
		return request.getDokumenter().stream()
				.flatMap(dokument -> dokument.getDokumentvarianter().stream())
				.map(DokumentVariant::getDokumentfilId)
				.filter(Objects::nonNull)
				.toList();
	}

	private static void validerIngenDuplikater(List<UUID> dokumentfilIder) {
		List<UUID> duplikater = dokumentfilIder.stream()
				.collect(Collectors.groupingBy(Function.identity(), TreeMap::new, Collectors.counting()))
				.entrySet().stream()
				.filter(entry -> entry.getValue() > 1)
				.map(Map.Entry::getKey)
				.toList();
		if (!duplikater.isEmpty()) {
			throw new InputValideringFeiletException(format("dokumentfilId kan bare brukes i én dokumentvariant. Fant følgende duplikater: %s", duplikater));
		}
	}

	private void validerTilstand(Set<UUID> dokumentfilIder) {
		Map<UUID, List<String>> feil = new TreeMap<>();
		Map<UUID, Dokumentfilopplasting> opplastinger = dokumentfilopplastingService.hentTilstander(dokumentfilIder);
		dokumenterTilstandFeil(dokumentfilIder, feil, opplastinger);
		if (erBruktAvJournalpost(opplastinger)) {
			throw new DokumentfilAlleredeBruktException(formatterFeilmelding(feil));
		}

		if (!feil.isEmpty()) {
			throw new InputValideringFeiletException(formatterFeilmelding(feil));
		}
	}

	private static void dokumenterTilstandFeil(Set<UUID> dokumentfilIder, Map<UUID, List<String>> feil, Map<UUID, Dokumentfilopplasting> opplastinger) {
		dokumentfilIder.forEach(dokumentfilId -> {
			Dokumentfilopplasting dokumentfilopplasting = opplastinger.get(dokumentfilId);
			if (dokumentfilopplasting == null) {
				leggTilFeil(feil, dokumentfilId, "finnes ikke");
			} else if (!dokumentfilopplasting.erLastetOpp()) {
				leggTilFeil(feil, dokumentfilId, format("har tilstand=%s, forventet %s", dokumentfilopplasting.getTilstand(), LASTET_OPP));
			}
		});
	}

	private static boolean erBruktAvJournalpost(Map<UUID, Dokumentfilopplasting> opplastinger) {
		return opplastinger.values().stream().anyMatch(Dokumentfilopplasting::erBruktAvJournalpost);
	}

	private void validerFinnesIDokarkivMellomlager(Set<UUID> dokumentfilIder) {
		Map<UUID, List<String>> feil = new TreeMap<>();
		Set<String> finnes = dokarkivMellomlagerBucketStorage.existsObjects(dokumentfilIder.stream()
				.map(UUID::toString)
				.toList());
		dokumentfilIder.stream()
				.filter(dokumentfilId -> !finnes.contains(dokumentfilId.toString()))
				.forEach(dokumentfilId -> leggTilFeil(feil, dokumentfilId, "finnes ikke i dokarkivmellomlager"));

		if (!feil.isEmpty()) {
			throw new InputValideringFeiletException(formatterFeilmelding(feil));
		}
	}

	private static void leggTilFeil(Map<UUID, List<String>> feil, UUID dokumentfilId, String aarsak) {
		feil.computeIfAbsent(dokumentfilId, _ -> new ArrayList<>()).add(aarsak);
	}
}
