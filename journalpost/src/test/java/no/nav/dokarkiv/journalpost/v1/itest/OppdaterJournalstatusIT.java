package no.nav.dokarkiv.journalpost.v1.itest;

import no.nav.dokarkiv.core.domain.codes.AksjonsTypeCode;
import no.nav.dokarkiv.core.domain.codes.JournalStatusCode;
import no.nav.dokarkiv.core.domain.codes.JournalpostTypeCode;
import no.nav.dokarkiv.core.domain.entities.Journalpost;
import no.nav.dokarkiv.journalpost.v1.api.oppdaterjournalstatus.OppdaterJournalstatusRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.transaction.TestTransaction;

import java.util.stream.Stream;

import static no.nav.dokarkiv.core.util.TestdataFactory.createJournalpost;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class OppdaterJournalstatusIT extends AbstractJournalpostIT {

	@ParameterizedTest
	@MethodSource
	void successfullyOppdaterJournalstatusForJournalpost(JournalStatusCode opprinneligJournalStatusCode, String statusEndresTil, JournalStatusCode journalStatusResult, AksjonsTypeCode aksjonsTypeCode) {
		Journalpost journalpost = buildAndCommit(createJournalpost(null, JournalpostTypeCode.I, opprinneligJournalStatusCode));

		restTestClient.patch()
				.uri(apiJournalpostPath(journalpost.getJournalpostId() + OPPDATER_JOURNALSTATUS))
				.headers(headers -> headers.addAll(createHeadersWithOboToken(AZP_NAME_GOSYS, MS_USER_ID_WITHOUT_GROUP_ACCESS, joarkVedlikeholdGruppeId)))
				.body(new OppdaterJournalstatusRequest(statusEndresTil))
				.exchange()
				.expectStatus().isNoContent()
				.expectBody().isEmpty();

		TestTransaction.start();

		assertThat(journalpostTestRepository.findById(journalpost.getJournalpostId()))
				.hasValueSatisfying(endretJournalpost -> {
					assertThat(endretJournalpost.getChangeStamp().getUpdatedDate()).isAfter(journalpost.getChangeStamp().getCreatedDate());
					assertEquals(NAV_USER_NAME, endretJournalpost.getEndretAvNavn());
					assertThat(AZP_NAME_GOSYS).containsIgnoringCase(endretJournalpost.getEndretKildeNavn());
					assertEquals(NAV_USER_ID, endretJournalpost.getChangeStamp().getUpdatedBy());
					assertEquals(journalStatusResult, endretJournalpost.getJournalstatus());
				});

		assertThat(aksjonsLoggTestRepository.findAll())
				.singleElement()
				.satisfies(aksjonsLogg -> {
					assertThat(aksjonsLogg.getUtfoertAv()).isEqualTo(NAV_USER_ID);
					assertThat(aksjonsLogg.getAksjon()).isEqualTo(aksjonsTypeCode);
					assertThat(aksjonsLogg.getArkivElementEndringer()).hasSize(1);
				});

		TestTransaction.end();
	}

	static Stream<Arguments> successfullyOppdaterJournalstatusForJournalpost() {
		return Stream.of(
				Arguments.of(JournalStatusCode.U, "MOTTATT", JournalStatusCode.M, AksjonsTypeCode.TILBAKE_TIL_MOTTATT),
				Arguments.of(JournalStatusCode.M, "UKJENT_BRUKER", JournalStatusCode.UB, AksjonsTypeCode.UKJENT_BRUKER),
				Arguments.of(JournalStatusCode.M, "UTGAAR", JournalStatusCode.U, AksjonsTypeCode.UTGAAR),
				Arguments.of(JournalStatusCode.J, "UTGAAR", JournalStatusCode.U, AksjonsTypeCode.UTGAAR)
		);
	}

	@Test
	void shouldReceiveForbiddenStatusIfJoarkVedlikeholdClaimMissingInToken() {
		Journalpost journalpost = buildAndCommit(createJournalpost(null, JournalpostTypeCode.I, JournalStatusCode.M));

		restTestClient.patch()
				.uri(apiJournalpostPath(journalpost.getJournalpostId() + OPPDATER_JOURNALSTATUS))
				.headers(headers -> headers.addAll(createHeadersWithOboToken(AZP_NAME_GOSYS, MS_USER_ID_WITHOUT_GROUP_ACCESS)))
				.body(new OppdaterJournalstatusRequest("UKJENT_BRUKER"))
				.exchange()
				.expectStatus().isForbidden();
	}

	@Test
	void shouldReceiveUnauthorizedIfNotEntraIdOboToken() {
		Journalpost journalpost = buildAndCommit(createJournalpost(null, JournalpostTypeCode.I, JournalStatusCode.M));

		restTestClient.patch()
				.uri(apiJournalpostPath(journalpost.getJournalpostId() + OPPDATER_JOURNALSTATUS))
				.headers(headers -> headers.addAll(createHeadersWithServiceUserToken()))
				.body(new OppdaterJournalstatusRequest("UKJENT_BRUKER"))
				.exchange()
				.expectStatus().isUnauthorized();
	}

	@Test
	void denyOppdaterJournalstatusForJournalpostWithInvalidStatus() {
		Journalpost journalpost = buildAndCommit(createJournalpost(null, JournalpostTypeCode.I, JournalStatusCode.A));

		restTestClient.patch()
				.uri(apiJournalpostPath(journalpost.getJournalpostId() + OPPDATER_JOURNALSTATUS))
				.headers(headers -> headers.addAll(createHeadersWithOboToken(AZP_NAME_GOSYS, MS_USER_ID_WITHOUT_GROUP_ACCESS, joarkVedlikeholdGruppeId)))
				.body(new OppdaterJournalstatusRequest("UKJENT_BRUKER"))
				.exchange()
				.expectStatus().isBadRequest()
				.expectBody(String.class).value(body -> assertThat(body).contains("Journalpost har ikke en av gyldige statuser [J, M, U, MO, UB]"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"UKJENT_BRUKER", "MOTTATT"})
	void denyOppdaterJournalstatusFromJournalfoertToNotUtgaar(String statusEndresTil) {
		Journalpost journalpost = buildAndCommit(createJournalpost(null, JournalpostTypeCode.I, JournalStatusCode.J));

		restTestClient.patch()
				.uri(apiJournalpostPath(journalpost.getJournalpostId() + OPPDATER_JOURNALSTATUS))
				.headers(headers -> headers.addAll(createHeadersWithOboToken(AZP_NAME_GOSYS, MS_USER_ID_WITHOUT_GROUP_ACCESS, joarkVedlikeholdGruppeId)))
				.body(new OppdaterJournalstatusRequest(statusEndresTil))
				.exchange()
				.expectStatus().isBadRequest()
				.expectBody(String.class).value(body -> assertThat(body).contains("Journalpost har status J og kan kun endres til UTGAAR"));
	}

	@Test
	void denyOppdaterJournalstatusForJournalpostWithInvalidType() {
		Journalpost journalpost = buildAndCommit(createJournalpost(null, JournalpostTypeCode.N, JournalStatusCode.M));

		restTestClient.patch()
				.uri(apiJournalpostPath(journalpost.getJournalpostId() + OPPDATER_JOURNALSTATUS))
				.headers(headers -> headers.addAll(createHeadersWithOboToken(AZP_NAME_GOSYS, MS_USER_ID_WITHOUT_GROUP_ACCESS, joarkVedlikeholdGruppeId)))
				.body(new OppdaterJournalstatusRequest("UKJENT_BRUKER"))
				.exchange()
				.expectStatus().isBadRequest()
				.expectBody(String.class).value(body -> assertThat(body).contains("Journalpost er ikke av type Inngående"));
	}

	@Test
	void denyOppdaterJournalstatusForJournalpostWithInvalidEndresTil() {
		Journalpost journalpost = buildAndCommit(createJournalpost(null, JournalpostTypeCode.I, JournalStatusCode.M));

		restTestClient.patch()
				.uri(apiJournalpostPath(journalpost.getJournalpostId() + OPPDATER_JOURNALSTATUS))
				.headers(headers -> headers.addAll(createHeadersWithOboToken(AZP_NAME_GOSYS, MS_USER_ID_WITHOUT_GROUP_ACCESS, joarkVedlikeholdGruppeId, "Secondary-group")))
				.body(new OppdaterJournalstatusRequest("BRUKJENT_UKER"))
				.exchange()
				.expectStatus().isBadRequest()
				.expectBody(String.class).value(body -> assertThat(body).containsIgnoringCase("Ugyldig verdi for Journalstatus: BRUKJENT_UKER"));
	}
}
