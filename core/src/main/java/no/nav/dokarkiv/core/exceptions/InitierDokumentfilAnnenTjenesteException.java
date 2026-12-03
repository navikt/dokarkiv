package no.nav.dokarkiv.core.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
public class InitierDokumentfilAnnenTjenesteException extends DokarkivFunctionalException {
	public InitierDokumentfilAnnenTjenesteException(String message) {
		super(message);
	}
}
