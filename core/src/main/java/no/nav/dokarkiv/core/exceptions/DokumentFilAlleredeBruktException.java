package no.nav.dokarkiv.core.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(code = HttpStatus.UNPROCESSABLE_CONTENT)
public class DokumentFilAlleredeBruktException extends DokarkivFunctionalException {

	public DokumentFilAlleredeBruktException(String message) {
		super(message);
	}
}
