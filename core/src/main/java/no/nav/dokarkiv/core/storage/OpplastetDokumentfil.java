package no.nav.dokarkiv.core.storage;

import java.time.LocalDateTime;

public record OpplastetDokumentfil(
		String crc32cBase64,
		long antallBytes,
		LocalDateTime datoLastetOpp
) {
}
