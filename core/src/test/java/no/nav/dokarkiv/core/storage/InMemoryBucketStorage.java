package no.nav.dokarkiv.core.storage;

import no.nav.dokarkiv.core.exceptions.DokarkivTechnicalException;
import no.nav.dokarkiv.core.exceptions.InputValideringFeiletException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static no.nav.dokarkiv.core.util.Crc32c.base64;

public class InMemoryBucketStorage implements BucketStorageOperations {

	private final Map<String, byte[]> objects = new ConcurrentHashMap<>();
	private final Set<String> heldObjects = ConcurrentHashMap.newKeySet();

	@Override
	public OpplastetDokumentfil uploadObject(String objectName, InputStream inputStream, String contentType, String crc32cBase64) {
		try {
			byte[] bytes = inputStream.readAllBytes();
			String beregnetCrc32c = base64(bytes);
			if (!beregnetCrc32c.equals(crc32cBase64)) {
				throw new InputValideringFeiletException(String.format(
						"crc32c-sjekksum av mottatt payload stemmer ikke med Content-Digest crc32c=%s for objectName=%s", crc32cBase64, objectName));
			}
			objects.put(objectName, bytes);
			return new OpplastetDokumentfil(beregnetCrc32c, bytes.length, LocalDateTime.now());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public SignertOpplasting signertOpplasting(String objectName, String contentType, String crc32cBase64, long antallBytes, long varighetSekunder) {
		return new SignertOpplasting(java.net.URI.create("https://storage.test.invalid/" + objectName));
	}

	@Override
	public OpplastetDokumentfil getObjectMetadata(String objectName) {
		byte[] bytes = objects.get(objectName);
		if(bytes == null) {
			return null;
		}
		String beregnetCrc32c = base64(bytes);
		return new OpplastetDokumentfil(beregnetCrc32c, bytes.length, LocalDateTime.now());
	}

	@Override
	public Set<String> existsObjects(Collection<String> objectNames) {
		return objectNames.stream()
				.filter(objects::containsKey)
				.collect(Collectors.toSet());
	}

	@Override
	public int holdObjects(Collection<String> objectNames) {
		List<String> mangler = objectNames.stream()
				.filter(objectName -> !objects.containsKey(objectName))
				.toList();
		if (!mangler.isEmpty()) {
			throw new DokarkivTechnicalException(String.format("Kan ikke sette hold på blobs med objectNames=%s. De finnes ikke.", mangler));
		}
		heldObjects.addAll(objectNames);
		return objectNames.size();
	}

	public boolean isHeld(String objectName) {
		return heldObjects.contains(objectName);
	}

	public byte[] getObject(String objectName) {
		return objects.get(objectName);
	}

	public void clear() {
		objects.clear();
		heldObjects.clear();
	}
}
