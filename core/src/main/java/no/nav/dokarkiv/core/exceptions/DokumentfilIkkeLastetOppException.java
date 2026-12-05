package no.nav.dokarkiv.core.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DokumentfilIkkeLastetOppException extends DokarkivFunctionalException {

	public DokumentfilIkkeLastetOppException(String message) {
		super(message);
	}
}
