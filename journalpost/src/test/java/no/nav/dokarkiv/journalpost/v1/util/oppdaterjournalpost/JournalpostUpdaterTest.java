package no.nav.dokarkiv.journalpost.v1.util.oppdaterjournalpost;

import no.nav.dokarkiv.core.domain.codes.JournalStatusCode;
import no.nav.dokarkiv.core.domain.codes.JournalpostTypeCode;
import no.nav.dokarkiv.core.domain.entities.Journalpost;
import no.nav.dokarkiv.core.exceptions.UgyldigAksjonsLoggException;
import no.nav.dokarkiv.core.repository.BrukerRepository;
import no.nav.dokarkiv.journalpost.v1.api.OppdaterDistribusjonsinfoRequest;
import no.nav.dokarkiv.journalpost.v1.api.OppdaterJournalpostRequest;
import no.nav.dokarkiv.journalpost.v1.api.Tilleggsopplysning;
import no.nav.dokarkiv.journalpost.v1.util.TestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static no.nav.dokarkiv.core.CoreConfig.ZONEID_NORGE;
import static no.nav.dokarkiv.core.domain.codes.JournalStatusCode.E;
import static no.nav.dokarkiv.core.domain.codes.JournalpostTypeCode.U;
import static no.nav.dokarkiv.journalpost.v1.util.TestDataUtils.createEnkelJournalpost;
import static no.nav.dokarkiv.journalpost.v1.util.TestDataUtils.createJournalpostForOppdatering;
import static no.nav.dokarkiv.journalpost.v1.util.TestUtils.DATO_MOTTATT_1;
import static no.nav.dokarkiv.journalpost.v1.util.TestUtils.MOTTAT_DATO;
import static no.nav.dokarkiv.journalpost.v1.util.TestUtils.createPutOppdaterJournalpostRequest;
import static no.nav.dokarkiv.journalpost.v1.util.TestUtils.createPutOppdaterJournalpostRequestUtenDatoMottat;
import static no.nav.dokarkiv.journalpost.v1.util.TestUtils.createPutOppdaterJournalpostRequestWithDatoMottat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class JournalpostUpdaterTest {
	@Mock
	private BrukerRepository brukerRepositoryMock;
	@Mock
	private AvsenderMottakerUpdater avsenderMottakerUpdaterMock;

	private OppdaterJournalpostRequest oppdaterJournalpostRequest;
	private Journalpost journalpost;

	@InjectMocks
	private JournalpostUpdater updater;

	@Test
	public void shouldUpdateJournalpost() throws UgyldigAksjonsLoggException {
		oppdaterJournalpostRequest = createPutOppdaterJournalpostRequest();
		journalpost = createEnkelJournalpost();

		assertThat(journalpost.getBrukere()).hasSize(2);

		updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertThat(journalpost.getFagomrade().name()).isEqualTo(oppdaterJournalpostRequest.getTema());
		assertThat(journalpost.getInnhold()).isEqualTo(oppdaterJournalpostRequest.getTittel());
		assertThat(journalpost.getBrukere()).hasSize(1);
		verify(avsenderMottakerUpdaterMock).updateAvsenderMottaker(eq(journalpost), eq(oppdaterJournalpostRequest), any(ChangeTracker.class));
	}

	@Test
	public void shouldNotClearBrukerListeVedOppdateringAvEksisterende() throws UgyldigAksjonsLoggException {
		oppdaterJournalpostRequest = createPutOppdaterJournalpostRequest();

		journalpost = createJournalpostForOppdatering();

		updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertThat(journalpost.getBrukere()).hasSize(1);
	}

	@Test
	public void shouldNotIncrementAntallReturWhenDateIsEquals() throws UgyldigAksjonsLoggException {
		LocalDate earliest = LocalDate.of(2025, 4, 23);
		oppdaterJournalpostRequest = TestUtils.createPutOppdaterJournalpostRequestWithDatoRetur(earliest);

		journalpost = createEnkelJournalpost();
		assertNull(journalpost.getAntallRetur());

		updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertEquals(1, journalpost.getAntallRetur().intValue());
		updater.updateFields(journalpost, oppdaterJournalpostRequest);
		assertEquals(1, journalpost.getAntallRetur().intValue());

		oppdaterJournalpostRequest = TestUtils.createPutOppdaterJournalpostRequestWithDatoRetur(earliest.plusDays(1));
		updater.updateFields(journalpost, oppdaterJournalpostRequest);
		assertEquals(2, journalpost.getAntallRetur().intValue());
		updater.updateFields(journalpost, oppdaterJournalpostRequest);
		assertEquals(2, journalpost.getAntallRetur().intValue());
	}

	@Test
	public void shouldUpdateJPMottattDatoWithNullWhenJpErInngaaendeAndRequestMottattDatoNull() throws UgyldigAksjonsLoggException {
		oppdaterJournalpostRequest = createPutOppdaterJournalpostRequestUtenDatoMottat();
		journalpost = createJournalpostForOppdatering();

		updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertEquals(MOTTAT_DATO, journalpost.getMottattDato());
		assertEquals(JournalpostTypeCode.I, journalpost.getJournalposttype());
	}

	@Test
	public void shouldUpdateMottattDatoWhenJpErInngaaende() throws UgyldigAksjonsLoggException {
		oppdaterJournalpostRequest = createPutOppdaterJournalpostRequestWithDatoMottat(DATO_MOTTATT_1);
		journalpost = createJournalpostForOppdatering();

		updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertEquals(DATO_MOTTATT_1, journalpost.getMottattDato());
		assertEquals(JournalpostTypeCode.I, journalpost.getJournalposttype());
	}

	@Test
	void shouldAddAllTilleggsopplysningerWhenJournalpostHasNone() {
		journalpost = createEnkelJournalpost();
		journalpost.setTilleggsopplysninger(new HashMap<>());
		oppdaterJournalpostRequest = OppdaterJournalpostRequest.builder()
				.tilleggsopplysninger(List.of(
						new Tilleggsopplysning("nyNokkel", "nyVerdi"),
						new Tilleggsopplysning("annenNokkel", "annenVerdi")))
				.build();

		ChangeTracker tracker = updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertThat(tracker.isEndretFlagg()).isTrue();
		assertThat(journalpost.getTilleggsopplysninger()).containsExactlyInAnyOrderEntriesOf(Map.of(
				"nyNokkel", "nyVerdi",
				"annenNokkel", "annenVerdi"));
	}

	@Test
	void shouldMergeTilleggsopplysningerAndOverwriteExistingNokkel() {
		journalpost = createEnkelJournalpost();
		var eksisterendeTilleggsopplysninger = new HashMap<>(Map.of(
				"beholdes", "eksisterendeVerdi",
				"overskrives", "gammelVerdi"));
		journalpost.setTilleggsopplysninger(eksisterendeTilleggsopplysninger);
		oppdaterJournalpostRequest = OppdaterJournalpostRequest.builder()
				.tilleggsopplysninger(List.of(
						new Tilleggsopplysning("overskrives", "nyVerdi"),
						new Tilleggsopplysning("nyNokkel", "nyVerdi")))
				.build();

		ChangeTracker tracker = updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertThat(tracker.isEndretFlagg()).isTrue();
		assertThat(journalpost.getTilleggsopplysninger())
				.isSameAs(eksisterendeTilleggsopplysninger)
				.containsExactlyInAnyOrderEntriesOf(Map.of(
						"beholdes", "eksisterendeVerdi",
						"overskrives", "nyVerdi",
						"nyNokkel", "nyVerdi"));
	}

	@Test
	void shouldCreateTilleggsopplysningerWhenDuplicateKeyInRequest() {
		journalpost = createEnkelJournalpost();

		oppdaterJournalpostRequest = OppdaterJournalpostRequest.builder()
				.tilleggsopplysninger(List.of(
						new Tilleggsopplysning("duplikat", "nyVerdi1"),
						new Tilleggsopplysning("duplikat", "nyVerdi2")))
				.build();

		ChangeTracker tracker = updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertThat(tracker.isEndretFlagg()).isTrue();
		assertThat(journalpost.getTilleggsopplysninger())
				.containsExactlyInAnyOrderEntriesOf(Map.of(
						"duplikat", "nyVerdi2"
				));
	}

	@ParameterizedTest
	@NullAndEmptySource
	void shouldNotChangeTilleggsopplysningerForNullOrEmptyInput(List<Tilleggsopplysning> tilleggsopplysninger) {
		journalpost = createEnkelJournalpost();
		var eksisterendeTilleggsopplysninger = new HashMap<>(Map.of("nokkel", "verdi"));
		journalpost.setTilleggsopplysninger(eksisterendeTilleggsopplysninger);
		oppdaterJournalpostRequest = OppdaterJournalpostRequest.builder()
				.tilleggsopplysninger(tilleggsopplysninger)
				.build();

		ChangeTracker tracker = updater.updateFields(journalpost, oppdaterJournalpostRequest);

		assertThat(tracker.isEndretFlagg()).isFalse();
		assertThat(journalpost.getTilleggsopplysninger()).isSameAs(eksisterendeTilleggsopplysninger)
				.containsExactlyEntriesOf(Map.of("nokkel", "verdi"));
	}

	@ParameterizedTest
	@EnumSource(value = JournalStatusCode.class, names = {"FL", "FS"})
	public void shouldSetStatusEkspedertWhenJournalstatusIsGyldig(JournalStatusCode journalStatusCode) {
		journalpost = createEnkelJournalpost(journalStatusCode, U);
		OppdaterDistribusjonsinfoRequest request = OppdaterDistribusjonsinfoRequest.builder()
				.settStatusEkspedert(true)
				.build();

		updater.updateFields(journalpost, request);

		assertEquals(E, journalpost.getJournalstatus());
	}

	@ParameterizedTest
	@EnumSource(value = JournalStatusCode.class, names = {"FL", "FS"}, mode = EnumSource.Mode.EXCLUDE)
	public void shouldNotSetStatusEkspedertWhenJournalstatusIsUgyldig(JournalStatusCode journalStatusCode) {
		journalpost = createEnkelJournalpost(journalStatusCode, U);
		OppdaterDistribusjonsinfoRequest request = OppdaterDistribusjonsinfoRequest.builder()
				.settStatusEkspedert(true)
				.build();

		updater.updateFields(journalpost, request);

		assertEquals(journalStatusCode, journalpost.getJournalstatus());
	}

	@Test
	public void shouldSetStatusEkspedertAndDatoLestForEkspedertJournalpost() {
		journalpost = createEnkelJournalpost(E, U);
		OffsetDateTime datoLest = OffsetDateTime.now();
		OppdaterDistribusjonsinfoRequest request = OppdaterDistribusjonsinfoRequest.builder()
			.settStatusEkspedert(true)
			.datoLest(datoLest)
			.build();

		assertThat(journalpost.getLestDato()).isNull();

		updater.updateFields(journalpost, request);

		assertEquals(E, journalpost.getJournalstatus());
		assertThat(journalpost.getLestDato()).isCloseTo(datoLest.atZoneSameInstant(ZONEID_NORGE).toLocalDateTime(), within(100, ChronoUnit.MILLIS));
	}
}