package no.nav.dokarkiv.journalpost.v1.services;

import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.core.exceptions.DokumentfilIkkeLastetOppException;
import no.nav.dokarkiv.core.storage.BucketStorageOperations;
import no.nav.dokarkiv.core.storage.OpplastetDokumentfil;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

import static no.nav.dokarkiv.core.CoreConfig.ZONEID_NORGE;
import static no.nav.dokarkiv.journalpost.v1.services.FullfoerDokumentfilopplastingResult.Utfall.LASTET_OPP;
import static no.nav.dokarkiv.journalpost.v1.services.FullfoerDokumentfilopplastingResult.Utfall.TEKNISK_RETRY;
import static no.nav.dokarkiv.journalpost.v1.services.FullfoerDokumentfilopplastingResult.fra;

@Component
public class FullfoerDokumentfilopplastingService {

	private final DokumentfilopplastingService dokumentfilopplastingService;
	private final BucketStorageOperations dokarkivMellomlagerBucketStorage;

	public FullfoerDokumentfilopplastingService(DokumentfilopplastingService dokumentfilopplastingService,
												BucketStorageOperations dokarkivMellomlagerBucketStorage) {
		this.dokumentfilopplastingService = dokumentfilopplastingService;
		this.dokarkivMellomlagerBucketStorage = dokarkivMellomlagerBucketStorage;
	}

	public FullfoerDokumentfilopplastingResult fullfoerDokumentfilopplasting(UUID dokumentfilId) {
		var opplasting = dokumentfilopplastingService.hentOpplasting(dokumentfilId);
		if (!opplasting.erUnderOpplasting()) {
			return fra(TEKNISK_RETRY, opplasting);
		}

		String objectName = dokumentfilId.toString();
		OpplastetDokumentfil opplastetDokumentfil = dokarkivMellomlagerBucketStorage.getObjectMetadata(objectName);
		if (opplastetDokumentfil == null) {
			throw new DokumentfilIkkeLastetOppException("dokumentfilId=%s finnes ikke i dokarkivmellomlager".formatted(dokumentfilId));
		}

		Dokumentfilopplasting dokumentfilopplasting = dokumentfilopplastingService.hentOpplasting(dokumentfilId);
		if(!dokumentfilopplasting.erUnderOpplasting()) {
			return FullfoerDokumentfilopplastingResult.fra(TEKNISK_RETRY, dokumentfilopplasting);
		}
		Dokumentfilopplasting fullfoert = dokumentfilopplastingService.fullfoerDirekteOpplasting(dokumentfilId, opplastetDokumentfil.datoLastetOpp());
		return FullfoerDokumentfilopplastingResult.fra(LASTET_OPP, fullfoert);
	}
}
