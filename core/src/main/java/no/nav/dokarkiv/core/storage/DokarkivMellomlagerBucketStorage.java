package no.nav.dokarkiv.core.storage;

import com.google.api.client.http.HttpResponseException;
import com.google.cloud.BatchResult;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.HttpMethod;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.Storage.BlobTargetOption;
import com.google.cloud.storage.Storage.BlobWriteOption;
import com.google.cloud.storage.StorageBatch;
import com.google.cloud.storage.StorageException;
import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.core.exceptions.DokarkivTechnicalException;
import no.nav.dokarkiv.core.exceptions.InputValideringFeiletException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.util.concurrent.TimeUnit.SECONDS;
import static no.nav.dokarkiv.core.CoreConfig.ZONEID_NORGE;
import static org.springframework.http.HttpHeaders.CONTENT_LENGTH;

/// Laster opp dokumentfiler til dokarkivmellomlager i Google Cloud Storage.
@Slf4j
public class DokarkivMellomlagerBucketStorage implements BucketStorageOperations {

	// Maks antall operasjoner i en GCS batch-request
	private static final int MAKS_BATCH_STORRELSE = 100;

	private final String bucket;
	private final Storage storage;

	public DokarkivMellomlagerBucketStorage(Storage storage, String bucket) {
		this.storage = storage;
		this.bucket = bucket;
	}

	@Override
	public OpplastetDokumentfil uploadObject(String objectName, InputStream inputStream, String contentType, String crc32cBase64) {
		try {
			BlobId blobId = BlobId.of(bucket, objectName);
			BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
					.setContentType(contentType)
					.setCrc32c(crc32cBase64)
					.build();
			Blob blob = storage.createFrom(blobInfo, inputStream, BlobWriteOption.crc32cMatch());
			return new OpplastetDokumentfil(blob.getCrc32c(),
					blob.getSize(),
					blob.getCreateTimeOffsetDateTime().atZoneSameInstant(ZONEID_NORGE).toLocalDateTime());
		} catch (StorageException e) {
			if (erCrc32cMismatch(e)) {
				throw new InputValideringFeiletException(String.format(
						"crc32c-sjekksum av mottatt payload stemmer ikke med Content-Digest crc32c=%s for objectName=%s", crc32cBase64, objectName), e.getCause());
			}
			throw new DokarkivTechnicalException(String.format("Feilet ved opplasting av dokument med objectName=%s til dokarkivmellomlager.", objectName), e);
		} catch (IOException | RuntimeException e) {
			throw new DokarkivTechnicalException(String.format("Feilet ved opplasting av dokument med objectName=%s til dokarkivmellomlager.", objectName), e);
		}
	}

	private static boolean erCrc32cMismatch(StorageException e) {
		if (e.getCause() instanceof HttpResponseException httpResponseException) {
			return httpResponseException.getStatusCode() == HTTP_BAD_REQUEST
					&& httpResponseException.getMessage().toLowerCase(Locale.ROOT).contains("crc32c");
		}
		return false;
	}

	@Override
	public SignertOpplasting signertOpplasting(String objectName, String contentType, String crc32cBase64, long antallBytes, long varighetSekunder) {
		try {
			BlobInfo blobInfo = BlobInfo.newBuilder(bucket, objectName)
					.setContentType(contentType)
					.build();
			java.net.URL url = storage.signUrl(blobInfo,
					varighetSekunder,
					SECONDS,
					Storage.SignUrlOption.withV4Signature(),
					Storage.SignUrlOption.httpMethod(HttpMethod.PUT),
					Storage.SignUrlOption.withContentType(),
					Storage.SignUrlOption.withExtHeaders(Map.of(
							"x-goog-hash", "crc32c=" + crc32cBase64,
							CONTENT_LENGTH, String.valueOf(antallBytes))));
			return new SignertOpplasting(url.toURI());
		} catch (RuntimeException | java.net.URISyntaxException e) {
			throw new DokarkivTechnicalException(String.format("Feilet ved generering av signert opplastings-URL for objectName=%s", objectName), e);
		}
	}

	@Override
	public OpplastetDokumentfil getObjectMetadata(String objectName) {
		BlobId blobId = BlobId.of(bucket, objectName);
		Blob blob = storage.get(blobId);
		if (blob == null) {
			return null;
		}
		return new OpplastetDokumentfil(blob.getCrc32c(),
				blob.getSize(),
				blob.getCreateTimeOffsetDateTime().atZoneSameInstant(ZONEID_NORGE).toLocalDateTime());
	}

	@Override
	public Set<String> existsObjects(Collection<String> objectNames) {
		if (objectNames.isEmpty()) {
			return Set.of();
		}

		try {
			List<BlobId> blobIds = objectNames.stream()
					.map(objectName -> BlobId.of(bucket, objectName))
					.toList();
			return storage.get(blobIds)
					.stream()
					.filter(Objects::nonNull)
					.filter(Blob::exists)
					.map(Blob::getName)
					.collect(Collectors.toSet());
		} catch (RuntimeException e) {
			throw new DokarkivTechnicalException(String.format("Feilet ved sjekk om blobs med objectNames=%s eksisterer i dokarkivmellomlager.", objectNames), e);
		}
	}

	@Override
	public int holdObjects(Collection<String> objectNames) {
		if (objectNames.isEmpty()) {
			return 0;
		}

		List<String> objectNameListe = List.copyOf(objectNames);
		try {
			List<Blob> blobs = storage.get(objectNameListe.stream()
					.map(objectName -> BlobId.of(bucket, objectName))
					.toList());

			List<String> mangler = IntStream.range(0, blobs.size())
					.filter(i -> blobs.get(i) == null || !blobs.get(i).exists())
					.mapToObj(objectNameListe::get)
					.toList();
			if (!mangler.isEmpty()) {
				throw new DokarkivTechnicalException(String.format("Kan ikke sette hold på blobs med objectNames=%s. De finnes ikke i dokarkivmellomlager.", mangler));
			}

			List<Blob> utenHold = blobs.stream()
					.filter(blob -> blob.getTemporaryHold() == null || !blob.getTemporaryHold())
					.toList();
			if (utenHold.size() < blobs.size()) {
				log.info("Hopper over {} blobs som allerede har hold i bucket", blobs.size() - utenHold.size());
			}

			Set<String> feilet = ConcurrentHashMap.newKeySet();
			for (int fra = 0; fra < utenHold.size(); fra += MAKS_BATCH_STORRELSE) {
				holdBatch(utenHold.subList(fra, Math.min(fra + MAKS_BATCH_STORRELSE, utenHold.size())), feilet);
			}

			if (!feilet.isEmpty()) {
				throw new DokarkivTechnicalException(String.format("Feilet ved setting av hold på blobs med objectNames=%s i dokarkivmellomlager.", feilet));
			}
			return utenHold.size();
		} catch (DokarkivTechnicalException e) {
			throw e;
		} catch (RuntimeException e) {
			throw new DokarkivTechnicalException(String.format("Feilet ved setting av hold på blobs med objectNames=%s i dokarkivmellomlager.", objectNames), e);
		}
	}

	private void holdBatch(List<Blob> blobs, Set<String> feilet) {
		StorageBatch batch = storage.batch();
		blobs.forEach(blob -> {
			BlobInfo medHold = BlobInfo.newBuilder(blob.getBlobId())
					.setTemporaryHold(true)
					.build();
			// generationMatch sikrer at hold kun settes på den versjonen av objektet som ble validert
			batch.update(medHold, BlobTargetOption.generationMatch(blob.getGeneration()))
					.notify(new BatchResult.Callback<>() {
						@Override
						public void success(Blob result) {
						}

						@Override
						public void error(StorageException exception) {
							log.warn("Feilet ved setting av hold på blob med objectName={}", blob.getName(), exception);
							feilet.add(blob.getName());
						}
					});
		});
		batch.submit();
	}
}
