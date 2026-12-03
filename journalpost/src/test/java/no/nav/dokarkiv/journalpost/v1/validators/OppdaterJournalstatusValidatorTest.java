package no.nav.dokarkiv.journalpost.v1.validators;

import no.nav.dokarkiv.core.domain.codes.JournalStatusCode;
import no.nav.dokarkiv.core.domain.codes.JournalpostTypeCode;
import no.nav.dokarkiv.core.domain.entities.Journalpost;
import no.nav.dokarkiv.core.exceptions.InputValideringFeiletException;
import no.nav.dokarkiv.core.exceptions.KanIkkeOppdatereJournalstatusException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static no.nav.dokarkiv.core.domain.codes.JournalStatusCode.J;
import static no.nav.dokarkiv.core.domain.codes.JournalStatusCode.M;
import static no.nav.dokarkiv.core.domain.codes.JournalStatusCode.U;
import static no.nav.dokarkiv.core.domain.codes.JournalpostTypeCode.I;
import static no.nav.dokarkiv.journalpost.v1.validators.OppdaterJournalstatusValidator.validateAndParseJournalStatus;
import static no.nav.dokarkiv.journalpost.v1.validators.OppdaterJournalstatusValidator.validateOppdaterJournalstatus;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

class OppdaterJournalstatusValidatorTest {

	@ParameterizedTest
	@EnumSource(value = JournalStatusCode.class, names = {"M", "MO", "U", "UB", "J"})
	void shouldValidateInngaaendeJournalpostWithAllowedStatus(JournalStatusCode journalstatus) {
		Journalpost journalpost = Journalpost.builder()
				.journalposttype(I)
				.journalstatus(journalstatus)
				.build();

		assertThatNoException().isThrownBy(() -> validateOppdaterJournalstatus(journalpost, U));
	}

	@ParameterizedTest
	@EnumSource(value = JournalStatusCode.class, names = {"M", "MO", "U", "UB", "J"}, mode = EnumSource.Mode.EXCLUDE)
	void shouldRejectInngaaendeJournalpostWithInvalidStatus(JournalStatusCode journalstatus) {
		Journalpost journalpost = Journalpost.builder()
				.journalposttype(I)
				.journalstatus(journalstatus)
				.build();

		assertThatExceptionOfType(KanIkkeOppdatereJournalstatusException.class)
				.isThrownBy(() -> validateOppdaterJournalstatus(journalpost, U))
				.withMessage("Kan ikke oppdatere journalstatus for journalpost: " +
						"Journalpost har ikke en av gyldige statuser [J, M, U, MO, UB] (var " + journalstatus.name() + ")");
	}

	@ParameterizedTest
	@EnumSource(value = JournalpostTypeCode.class, names = "I", mode = EnumSource.Mode.EXCLUDE)
	void shouldRejectNonInngaaendeJournalpostWithAllowedStatus(JournalpostTypeCode journalposttype) {
		Journalpost journalpost = Journalpost.builder()
				.journalposttype(journalposttype)
				.journalstatus(M)
				.build();

		assertThatExceptionOfType(KanIkkeOppdatereJournalstatusException.class)
				.isThrownBy(() -> validateOppdaterJournalstatus(journalpost, U))
				.withMessage("Kan ikke oppdatere journalstatus for journalpost: " +
						"Journalpost er ikke av type Inngående (var " + journalposttype.name() + ")");
	}

	@ParameterizedTest
	@EnumSource(value = JournalStatusCode.class, names = {"M", "UB"})
	void shouldRejectJournalfoertToNotUtgaar(JournalStatusCode newStatus) {
		Journalpost journalpost = Journalpost.builder()
				.journalposttype(I)
				.journalstatus(J)
				.build();

		assertThatExceptionOfType(KanIkkeOppdatereJournalstatusException.class)
				.isThrownBy(() -> validateOppdaterJournalstatus(journalpost, newStatus))
				.withMessage("Kan ikke oppdatere journalstatus for journalpost: Journalpost har status J og kan kun endres til UTGAAR");
	}

	@ParameterizedTest
	@CsvSource({
			"UTGAAR, U",
			"UKJENT_BRUKER, UB",
			"MOTTATT, M"
	})
	void shouldParseAllowedJournalstatus(String journalstatus, JournalStatusCode expectedStatus) {
		assertThat(validateAndParseJournalStatus(journalstatus)).isEqualTo(expectedStatus);
	}

	@Test
	void shouldRejectInvalidJournalstatus() {
		assertThatExceptionOfType(InputValideringFeiletException.class)
				.isThrownBy(() -> validateAndParseJournalStatus("UGYLDIG"))
				.withMessage("Ugyldig verdi for Journalstatus: UGYLDIG");
	}

}
