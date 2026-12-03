package no.nav.dokarkiv.journalpost.v1.services;

import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;
import no.nav.dokarkiv.core.exceptions.DokarkivTechnicalException;
import no.nav.dokarkiv.core.storage.BucketStorageOperations;
import no.nav.dokarkiv.core.storage.OpplastetDokumentfil;
import no.nav.dokarkiv.journalpost.v1.validators.Crc32cContentDigest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.UUID;

import static java.lang.String.format;
import static no.nav.dokarkiv.core.util.Digest.getSha256Instance;
import static no.nav.dokarkiv.journalpost.v1.services.DokumentfilopplastingService.dokumentfilUnderOpplastingException;
import static no.nav.dokarkiv.journalpost.v1.services.LastOppDokumentfilResult.Utfall.LASTET_OPP;
import static no.nav.dokarkiv.journalpost.v1.services.LastOppDokumentfilResult.Utfall.TEKNISK_RETRY;

@Slf4j
@Service
public class LastOppDokumentfilService {

	private final DokumentfilopplastingService dokumentfilopplastingService;
	private final BucketStorageOperations dokarkivMellomlagerBucketStorage;

	public LastOppDokumentfilService(DokumentfilopplastingService dokumentfilopplastingService,
									 BucketStorageOperations dokarkivMellomlagerBucketStorage) {
		this.dokumentfilopplastingService = dokumentfilopplastingService;
		this.dokarkivMellomlagerBucketStorage = dokarkivMellomlagerBucketStorage;
	}

	public LastOppDokumentfilResult lastOppDokumentfil(String idempotencyKey, Crc32cContentDigest crc32cContentDigest, String contentType, InputStream inputStream) {
		Dokumentfilopplasting dokumentfilopplasting = hentDokumentfilopplasting(idempotencyKey, contentType, crc32cContentDigest);
		if (!dokumentfilopplasting.erUnderOpplasting()) {
			return LastOppDokumentfilResult.fra(TEKNISK_RETRY, dokumentfilopplasting);
		}
		UUID dokumentfilId = dokumentfilopplasting.getDokumentfilId();
		ValidertOpplasting validertOpplasting = lastOppOgValider(dokumentfilId, idempotencyKey, inputStream, contentType, crc32cContentDigest);
		Dokumentfilopplasting dokumentfilopplastingFerdig = dokumentfilopplastingService.ferdigstillOpplasting(dokumentfilId,
				validertOpplasting.antallBytes(), validertOpplasting.sha256Sjekksum());
		return LastOppDokumentfilResult.fra(LASTET_OPP, dokumentfilopplastingFerdig);
	}

	private Dokumentfilopplasting hentDokumentfilopplasting(String idempotencyKey, String mediaType, Crc32cContentDigest crc32cContentDigest) {
		try {
			return dokumentfilopplastingService.behandleIdempotensOgOpprett(idempotencyKey, mediaType, crc32cContentDigest);
		} catch (DataIntegrityViolationException e) {
			throw dokumentfilUnderOpplastingException(idempotencyKey);
		}
	}

	private ValidertOpplasting lastOppOgValider(UUID dokumentfilId, String eksternDokumentReferanseId, InputStream payload,
												String contentType, Crc32cContentDigest crc32cContentDigest) {
		MessageDigest sha256MessageDigest = getSha256Instance();

		try (DigestInputStream digestInputStream = new DigestInputStream(payload, sha256MessageDigest)) {
			OpplastetDokumentfil opplastetDokumentfil = dokarkivMellomlagerBucketStorage.uploadObject(dokumentfilId.toString(), digestInputStream, contentType, crc32cContentDigest.base64());

			return new ValidertOpplasting(opplastetDokumentfil.antallBytes(), sha256MessageDigest.digest());
		} catch (IOException e) {
			throw new DokarkivTechnicalException(format("Feilet ved lesing av payload for eksternDokumentReferanseId=%s", eksternDokumentReferanseId), e);
		}
	}

	private record ValidertOpplasting(long antallBytes, byte[] sha256Sjekksum) {
	}
}
