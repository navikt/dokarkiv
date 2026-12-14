package no.nav.dokarkiv.journalpost.v1.api.sladddokument;

import jakarta.persistence.EntityManager;
import no.nav.dokarkiv.core.domain.codes.FilTypeCode;
import no.nav.dokarkiv.core.domain.entities.DokumentFil;
import no.nav.dokarkiv.core.domain.entities.DokumentInfo;
import no.nav.dokarkiv.core.domain.entities.FilDetaljer;
import no.nav.dokarkiv.core.repository.DokumentFilRepository;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Optional;

import static no.nav.dokarkiv.core.MDCConstants.MDC_CONSUMER_ID;
import static no.nav.dokarkiv.core.domain.codes.VariantFormatCode.SLADDET;

@Component
class SladdetVariantService {

	private final DokumentFilRepository dokumentFilRepository;
	private final EntityManager entityManager;

	SladdetVariantService(DokumentFilRepository dokumentFilRepository, EntityManager entityManager) {
		this.dokumentFilRepository = dokumentFilRepository;
		this.entityManager = entityManager;
	}

	Resultat opprettEllerOppdater(DokumentInfo dokumentInfo, byte[] fil) {
		Optional<FilDetaljer> eksisterendeVariant = dokumentInfo.findFilDetaljerByVariantFormatAdmin(SLADDET);
		FilDetaljer variant = eksisterendeVariant
			.map(fildetaljer -> oppdater(fildetaljer, fil))
			.orElseGet(() -> opprett(dokumentInfo, fil));

		return new Resultat(variant.getFilUuid(), eksisterendeVariant.isPresent());
	}

	void slett(DokumentInfo dokumentInfo, FilDetaljer variant) {
		DokumentFil dokumentFil = dokumentFilRepository.findByFilUuid(variant.getFilUuid());
		if (dokumentFil != null) {
			entityManager.remove(dokumentFil);
		}

		dokumentInfo.removeFilDetaljer(variant);
		entityManager.remove(variant);
	}

	private FilDetaljer oppdater(FilDetaljer variant, byte[] fil) {
		DokumentFil eksisterendeFil = dokumentFilRepository.findByFilUuid(variant.getFilUuid());
		String endretKildeNavn = MDC.get(MDC_CONSUMER_ID);

		if (eksisterendeFil != null) {
			eksisterendeFil.setFil(fil);
			variant.setFilstorrelse(String.valueOf(fil.length));
			eksisterendeFil.setEndretKildeNavn(endretKildeNavn);
		} else {
			variant.setFileContent(fil);
			dokumentFilRepository.persist(variant.createDokumentFil());
		}

		variant.setEndretKildeNavn(endretKildeNavn);

		return variant;
	}

	private FilDetaljer opprett(DokumentInfo dokumentInfo, byte[] fil) {
		FilDetaljer variant = FilDetaljer.builder()
			.filUuid(FilDetaljer.generateUuid())
			.filtype(FilTypeCode.PDF)
			.variantFormat(SLADDET)
			.fileContent(fil)
			.dokumentInfo(dokumentInfo)
			.build();
		variant.setOpprettetKildeNavn(MDC.get(MDC_CONSUMER_ID));

		dokumentInfo.addFilDetaljer(variant);
		dokumentFilRepository.persist(variant.createDokumentFil());

		return variant;
	}

	record Resultat(String filUuid, boolean alleredeSladdet) {
	}
}
