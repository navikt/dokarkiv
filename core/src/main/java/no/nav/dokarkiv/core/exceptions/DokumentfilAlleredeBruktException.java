package no.nav.dokarkiv.core.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(code = HttpStatus.UNPROCESSABLE_CONTENT)
public class DokumentfilAlleredeBruktException extends DokarkivFunctionalException {

	public DokumentfilAlleredeBruktException(String message) {
		super(message);
	}
}
