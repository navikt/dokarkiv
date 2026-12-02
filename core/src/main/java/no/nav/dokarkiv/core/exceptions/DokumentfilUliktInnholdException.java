package no.nav.dokarkiv.core.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
public class DokumentfilUliktInnholdException extends DokarkivFunctionalException {

	public DokumentfilUliktInnholdException(String message) {
		super(message);
	}
}
