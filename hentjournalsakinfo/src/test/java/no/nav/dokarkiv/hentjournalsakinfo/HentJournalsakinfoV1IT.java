package no.nav.dokarkiv.hentjournalsakinfo;

import no.nav.dokarkiv.core.domain.codes.BrukerTypeCode;
import no.nav.dokarkiv.core.domain.codes.DokumentKategoriCode;
import no.nav.dokarkiv.core.domain.codes.DokumentStatusCode;
import no.nav.dokarkiv.core.domain.codes.FagomradeCode;
import no.nav.dokarkiv.core.domain.codes.FagsystemCode;
import no.nav.dokarkiv.core.domain.codes.FilTypeCode;
import no.nav.dokarkiv.core.domain.codes.JournalStatusCode;
import no.nav.dokarkiv.core.domain.codes.JournalpostTypeCode;
import no.nav.dokarkiv.core.domain.codes.MottaksKanalCode;
import no.nav.dokarkiv.core.domain.codes.UtsendingsKanalCode;
import no.nav.dokarkiv.core.domain.codes.VariantFormatCode;
import no.nav.dokarkiv.core.domain.entities.DokumentInfo;
import no.nav.dokarkiv.core.domain.entities.Journalpost;
import no.nav.dokarkiv.core.domain.entities.Sak;
import no.nav.dokarkiv.core.domain.entities.SkannetInnhold;
import no.nav.dokarkiv.hentjournalsakinfo.dto.DokumentInfoDto;
import no.nav.dokarkiv.hentjournalsakinfo.dto.JournalpostDto;
import no.nav.dokarkiv.hentjournalsakinfo.dto.LogiskVedleggDto;
import no.nav.dokarkiv.hentjournalsakinfo.dto.VariantDto;
import no.nav.dokarkiv.hentjournalsakinfo.rjoark900.FinnJournalposterRequestTo;
import no.nav.dokarkiv.hentjournalsakinfo.rjoark900.FinnJournalposterResponseTo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static no.nav.dokarkiv.core.domain.codes.InnsynCode.BRUK_STANDARDREGLER;
import static no.nav.dokarkiv.core.domain.codes.JournalStatusCode.FS;
import static no.nav.dokarkiv.core.domain.codes.JournalpostTypeCode.U;
import static no.nav.dokarkiv.core.domain.codes.SakStatusCode.AAPEN;
import static no.nav.dokarkiv.core.util.TestDataUtils.KANAL_REFERANSE_ID;
import static no.nav.dokarkiv.core.util.TestdataFactory.AKTOER_ID;
import static no.nav.dokarkiv.core.util.TestdataFactory.API_GSAK_ID;
import static no.nav.dokarkiv.core.util.TestdataFactory.AVSENDER_MOTTAKER_ID_TYPE;
import static no.nav.dokarkiv.core.util.TestdataFactory.AVSENDER_MOTTAKER_LAND;
import static no.nav.dokarkiv.core.util.TestdataFactory.AVSENDER_MOTTAKER_NAVN;
import static no.nav.dokarkiv.core.util.TestdataFactory.BREVKODE;
import static no.nav.dokarkiv.core.util.TestdataFactory.BRUKER_ID;
import static no.nav.dokarkiv.core.util.TestdataFactory.DOKUMENT_INFO_TITTEL;
import static no.nav.dokarkiv.core.util.TestdataFactory.DOKUMENT_TYPE_ID;
import static no.nav.dokarkiv.core.util.TestdataFactory.FIL;
import static no.nav.dokarkiv.core.util.TestdataFactory.FIL_NAVN;
import static no.nav.dokarkiv.core.util.TestdataFactory.GSAK_FAGSAKNR;
import static no.nav.dokarkiv.core.util.TestdataFactory.INNHOLD;
import static no.nav.dokarkiv.core.util.TestdataFactory.JOURNALFOERENDE_ENHET;
import static no.nav.dokarkiv.core.util.TestdataFactory.JOURNALFOERT_AV_NAVN;
import static no.nav.dokarkiv.core.util.TestdataFactory.OPPRETTET_AV_NAVN;
import static no.nav.dokarkiv.core.util.TestdataFactory.SKANNET_INNHOLD_TITTEL;
import static no.nav.dokarkiv.core.util.TestdataFactory.SKANNET_INNHOLD_TITTEL_2;
import static no.nav.dokarkiv.core.util.TestdataFactory.createDokumentInfo;
import static no.nav.dokarkiv.core.util.TestdataFactory.createDokumentInfoWithMoreData;
import static no.nav.dokarkiv.core.util.TestdataFactory.createPsakSaksrelasjon;
import static no.nav.dokarkiv.core.util.TestdataFactory.createSakForAktoerId;
import static no.nav.dokarkiv.core.util.TestdataFactory.createSaksrelasjon;
import static no.nav.dokarkiv.core.util.TestdataFactory.createVedleggRelasjon;
import static no.nav.dokarkiv.core.util.TestdataFactory.getDokumentInfoFromJpDokInfoRelasjoner;
import static no.nav.dokarkiv.hentjournalsakinfo.HentJournalsakinfoV1Controller.ROLE_CLAIM_TILGANG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.http.MediaType.APPLICATION_JSON;

class HentJournalsakinfoV1IT extends AbstractHentjournalsakinfoItest {

	private static final String FINNJOURNALPOSTER_PATH = "/rest/internal/safintern/hentjournalsakinfo/finnjournalposter";

	private static final Integer ANTALL_RETUR = 3;
	private static final String API_PSAK_ID = "90909090";
	private static final String AVSENDER_MOTTAKER_ID = "11111111111";
	private static final String TILLEGGOPPLYSNINGER_KEY = "tillegg";
	private static final String TILLEGGOPPLYSNINGER_VAL = "tillegg_verdi";

	@Test
	public void shouldReturnEmptyWhenResponseErNotFound() {
		FinnJournalposterResponseTo responseTo = finnJournalposterRest(createRequest(JournalStatusCode.U));
		assertThat(responseTo.getTilgangJournalposter()).hasSize(0);
	}

	@Test
	public void shouldFindAllJournalpostWithJournalstatusFS() {
		Journalpost ferdigstiltJournalpost1 = createUniqueJournalpost();
		Journalpost ferdigstiltJournalpost2 = createUniqueJournalpost();
		journalpostTestRepository.persist(ferdigstiltJournalpost1);
		journalpostTestRepository.persist(ferdigstiltJournalpost2);
		TestTransaction.flagForCommit();
		TestTransaction.end();

		FinnJournalposterRequestTo request = createRequest(JournalStatusCode.FS);
		request.setFoerste(2);
		FinnJournalposterResponseTo responseTo = finnJournalposterRest(request);

		assertThat(responseTo.getTilgangJournalposter()).hasSize(2);
	}

	@Test
	public void shouldFindAllJournalpostForGsakAndPsak() {
		Journalpost gsakJournalpost = createUniqueJournalpost();
		Journalpost psakJournalpost = createUniqueJournalpost();
		psakJournalpost.setSaksrelasjon(createPsakSaksrelasjon());
		journalpostTestRepository.persist(gsakJournalpost);
		journalpostTestRepository.persist(psakJournalpost);
		TestTransaction.flagForCommit();
		TestTransaction.end();
		FinnJournalposterRequestTo request = createRequest(JournalStatusCode.FS);
		request.setFoerste(2);
		request.setPsakSakIds(Collections.singletonList(API_PSAK_ID));

		FinnJournalposterResponseTo responseTo = finnJournalposterRest(request);

		assertThat(responseTo.getTilgangJournalposter()).hasSize(2);
	}

	@Test
	public void shouldMapMetadata() {
		populateInnsyn();
		Sak sak = createSakForAktoerId(FagomradeCode.RPO.name(), AKTOER_ID, "AO01", GSAK_FAGSAKNR);
		sakTestRepository.persist(sak);
		DokumentInfo vedlegg2 = createDokumentInfo();
		DokumentInfo vedlegg1 = createDokumentInfo();
		Journalpost journalpost = createUniqueJournalpost();
		createVedleggRelasjon(journalpost, vedlegg1);
		createVedleggRelasjon(journalpost, vedlegg2);
		journalpost.setSaksrelasjon(createSaksrelasjon(journalpost, sak.getSakId()));
		journalpostTestRepository.persist(journalpost);
		TestTransaction.flagForCommit();
		TestTransaction.end();

		FinnJournalposterRequestTo request = createRequest(JournalStatusCode.FS, sak.getSakId().toString());
		request.setFoerste(1);
		FinnJournalposterResponseTo responseTo = finnJournalposterRest(request);

		assertThat(responseTo.getTilgangJournalposter()).hasSize(1);
		JournalpostDto journalpostDto = responseTo.getTilgangJournalposter().get(0);

		assertThat(journalpostDto.getJournalpostId()).isEqualTo(journalpost.getJournalpostId());
		assertNull(journalpostDto.getPrevJournalpostId());
		assertNull(journalpostDto.getNextJournalpostId());
		assertThat(journalpostDto.getTotaltAntall()).isEqualTo(1L);
		assertThat(journalpostDto.getInnhold()).isEqualTo(INNHOLD);
		assertThat(journalpostDto.getFagomrade()).isEqualTo(FagomradeCode.RPO.name());
		assertThat(journalpostDto.getJournalstatus()).isEqualTo(JournalStatusCode.FS.name());
		assertThat(journalpostDto.getAvsenderMottakerId()).isEqualTo(AVSENDER_MOTTAKER_ID);
		assertThat(journalpostDto.getAvsenderMottakerIdType()).isEqualTo(AVSENDER_MOTTAKER_ID_TYPE.name());
		assertThat(journalpostDto.getAvsenderMottakerNavn()).isEqualTo(AVSENDER_MOTTAKER_NAVN);
		assertThat(journalpostDto.getAvsenderMottakerLand()).isEqualTo(AVSENDER_MOTTAKER_LAND);
		assertThat(journalpostDto.getJournalforendeEnhet()).isEqualTo(JOURNALFOERENDE_ENHET);
		assertThat(journalpostDto.getJournalfortAvNavn()).isEqualTo(JOURNALFOERT_AV_NAVN);
		assertThat(journalpostDto.getOpprettetAvNavn()).isEqualTo(OPPRETTET_AV_NAVN);
		assertThat(journalpostDto.getMottakskanal()).isEqualTo(MottaksKanalCode.NAV_NO.name());
		assertThat(journalpostDto.getUtsendingskanal()).isEqualTo(UtsendingsKanalCode.NAV_NO.name());
		assertThat(journalpostDto.getJournalposttype()).isEqualTo(JournalpostTypeCode.U.name());
		assertNotNull(journalpostDto.getDatoOpprettet());
		assertNull(journalpostDto.getSkjerming());
		assertThat(journalpostDto.getAntallRetur()).isEqualTo(ANTALL_RETUR.toString());
		assertThat(journalpostDto.getKanalReferanseId()).startsWith(KANAL_REFERANSE_ID);
		assertThat(journalpostDto.getInnsyn()).isEqualTo(BRUK_STANDARDREGLER.name());
		assertThat(journalpostDto.getInnsynbeskrivelse()).contains(BRUK_STANDARDREGLER.name());

		assertThat(journalpostDto.getSaksrelasjon().getAktoerId()).isEqualTo(AKTOER_ID);
		assertThat(journalpostDto.getSaksrelasjon().getApplikasjon()).isEqualTo("AO01");
		assertNull(journalpostDto.getSaksrelasjon().getOrgnr());
		assertThat(journalpostDto.getSaksrelasjon().getFagsystem()).isEqualTo(FagsystemCode.FS22.name());
		assertThat(journalpostDto.getSaksrelasjon().getTema()).isEqualTo(FagomradeCode.RPO.name());
		assertFalse(journalpostDto.getSaksrelasjon().isFeilregistrert());
		assertThat(journalpostDto.getSaksrelasjon().getSakId()).isEqualTo(sak.getSakId().toString());
		assertThat(journalpostDto.getSaksrelasjon().getOpprettetAv()).isEqualTo("Donald Duck");
		assertThat(journalpostDto.getSaksrelasjon().getFagsakNr()).isEqualTo(GSAK_FAGSAKNR);
		assertThat(journalpostDto.getSaksrelasjon().getSakStatus()).isEqualTo(AAPEN.name());

		assertThat(journalpostDto.getBruker().getBrukerId()).isEqualTo(BRUKER_ID);
		assertThat(journalpostDto.getBruker().getBrukerIdType()).isEqualTo(BrukerTypeCode.PERSON.name());

		assertThat(journalpostDto.getTilleggsopplysninger().get(0).getNokkel()).isEqualTo(TILLEGGOPPLYSNINGER_KEY);
		assertThat(journalpostDto.getTilleggsopplysninger().get(0).getVerdi()).isEqualTo(TILLEGGOPPLYSNINGER_VAL);

		assertThat(journalpostDto.getDokumenter()).hasSize(3);
		assertHoveddokument(journalpostDto.getDokumenter().get(0));
		assertVedlegg(journalpostDto.getDokumenter().get(1));
		assertVedlegg(journalpostDto.getDokumenter().get(2));
	}

	private static void assertHoveddokument(DokumentInfoDto dokumentInfo) {
		assertDokumentInfo(dokumentInfo);
		assertNotNull(dokumentInfo.getOrigJournalpostId());
	}

	private static void assertVedlegg(DokumentInfoDto dokumentInfo) {
		assertDokumentInfo(dokumentInfo);
		assertNull(dokumentInfo.getOrigJournalpostId());
	}

	private static void assertDokumentInfo(DokumentInfoDto dokumentInfo) {
		assertNotNull(dokumentInfo.getDokumentInfoId());
		assertThat(dokumentInfo.getDokumentstatus()).isEqualTo(DokumentStatusCode.FERDIGSTILT.name());
		assertNotNull(dokumentInfo.getDatoFerdigstilt());
		assertThat(dokumentInfo.getBrevkode()).isEqualTo(BREVKODE);
		assertThat(dokumentInfo.getDokumenttypeId()).isEqualTo(DOKUMENT_TYPE_ID);
		assertThat(dokumentInfo.getTittel()).isEqualTo(DOKUMENT_INFO_TITTEL);
		assertNull(dokumentInfo.getSkjerming());
		assertFalse(dokumentInfo.isKassert());
		assertThat(dokumentInfo.getKategori()).isEqualTo(DokumentKategoriCode.ES.name());

		assertNotNull(dokumentInfo.getLogiske().get(0).getVedleggId());
		assertThat(dokumentInfo.getLogiske().get(0).getTittel()).isEqualTo(SKANNET_INNHOLD_TITTEL);
		assertThat(dokumentInfo.getLogiske().get(1).getTittel()).isEqualTo(SKANNET_INNHOLD_TITTEL_2);

		assertThat(dokumentInfo.getVarianter()).hasSize(2);
		assertVariant(dokumentInfo.getVarianter(), VariantFormatCode.ARKIV);
		assertVariant(dokumentInfo.getVarianter(), VariantFormatCode.PRODUKSJON);
	}

	private static void assertVariant(List<VariantDto> varianter, VariantFormatCode variantFormatCode) {
		VariantDto variant = varianter.stream().filter(h -> VariantFormatCode.valueOf(h.getVariantf()) == variantFormatCode).findFirst().get();
		assertThat(variant.getVariantf()).isEqualTo(variantFormatCode.name());
		assertThat(variant.getFilnavn()).isEqualTo(FIL_NAVN);
		assertNotNull(variant.getFiluuid());
		assertThat(variant.getFiltype()).isEqualTo(FilTypeCode.PDF.name());
		assertThat(variant.getFilstorrelse()).isEqualTo(String.valueOf(FIL.length));
		assertNull(variant.getSkjerming());
	}

	@Test
	public void shouldReturnVedleggOrderedByRekkefoelgeAndRelasjonId() {
		populateInnsyn();
		DokumentInfo vedlegg4 = createDokumentInfo();
		dokumentInfoRepository.persist(vedlegg4);
		DokumentInfo vedlegg3 = createDokumentInfo();
		dokumentInfoRepository.persist(vedlegg3);
		DokumentInfo vedlegg1 = createDokumentInfo();
		dokumentInfoRepository.persist(vedlegg1);
		var skannetInnhold = vedlegg1.getSkannetInnholdListe().stream()
				.sorted(Comparator.comparing(SkannetInnhold::getSkannetInnholdId))
				.toList();
		skannetInnhold.get(0).setVedleggNr(1);
		skannetInnhold.get(1).setVedleggNr(0);
		DokumentInfo vedlegg2 = createDokumentInfo();
		dokumentInfoRepository.persist(vedlegg2);
		Journalpost journalpost = createUniqueJournalpost();
		DokumentInfo hoveddokument = getDokumentInfoFromJpDokInfoRelasjoner(journalpost, 0);
		createVedleggRelasjon(journalpost, vedlegg3);
		journalpostTestRepository.persist(journalpost);
		createVedleggRelasjon(journalpost, vedlegg4);
		journalpostTestRepository.persist(journalpost);
		createVedleggRelasjon(journalpost, vedlegg2, 2);
		journalpostTestRepository.persist(journalpost);
		createVedleggRelasjon(journalpost, vedlegg1, 1);
		journalpostTestRepository.persist(journalpost);
		TestTransaction.flagForCommit();
		TestTransaction.end();

		FinnJournalposterRequestTo request = createRequest(JournalStatusCode.FS);
		request.setFoerste(1);
		FinnJournalposterResponseTo responseTo = finnJournalposterRest(request);

		assertThat(responseTo.getTilgangJournalposter()).hasSize(1);
		JournalpostDto journalpostDto = responseTo.getTilgangJournalposter().get(0);
		assertThat(journalpostDto.getDokumenter()).hasSize(5);
		assertThat(journalpostDto.getDokumenter().get(0).getDokumentInfoId()).isEqualTo(hoveddokument.getDokumentInfoId());
		assertThat(journalpostDto.getDokumenter().get(1).getDokumentInfoId()).isEqualTo(vedlegg1.getDokumentInfoId());
		assertThat(
				journalpostDto.getDokumenter().get(1).getLogiske().stream()
						.map(LogiskVedleggDto::getVedleggId)
						.toList()).isEqualTo(List.of(
				skannetInnhold.get(1).getSkannetInnholdId().toString(),
				skannetInnhold.get(0).getSkannetInnholdId().toString()));
		assertThat(journalpostDto.getDokumenter().get(2).getDokumentInfoId()).isEqualTo(vedlegg2.getDokumentInfoId());
		assertThat(journalpostDto.getDokumenter().get(3).getDokumentInfoId()).isEqualTo(vedlegg3.getDokumentInfoId());
		assertThat(journalpostDto.getDokumenter().get(4).getDokumentInfoId()).isEqualTo(vedlegg4.getDokumentInfoId());
		assertThat(journalpostDto.getInnsyn()).isEqualTo(BRUK_STANDARDREGLER.name());
		assertThat(journalpostDto.getInnsynbeskrivelse()).contains(BRUK_STANDARDREGLER.name());
	}

	@Test
	public void shouldReturnNewDokumentInfo() {
		DokumentInfo vedlegg = createDokumentInfoWithMoreData();
		Journalpost journalpost = createUniqueJournalpost();
		createVedleggRelasjon(journalpost, vedlegg);
		journalpostTestRepository.persist(journalpost);
		TestTransaction.flagForCommit();
		TestTransaction.end();

		FinnJournalposterRequestTo request = createRequest(JournalStatusCode.FS);
		request.setFoerste(1);
		FinnJournalposterResponseTo responseTo = finnJournalposterRest(request);

		DokumentInfoDto dokumentInfoDto = responseTo.getTilgangJournalposter().get(0).getDokumenter().get(1);

		assertThat(dokumentInfoDto.getKategori()).isEqualTo(DokumentKategoriCode.B.name());
		assertThat(dokumentInfoDto.isSensitivt()).isTrue();
	}

	@Test
	public void shouldTestPadding() {
		finnJournalposterRest(createPaddingRequest(1, 1));
		finnJournalposterRest(createPaddingRequest(6, 6));
		finnJournalposterRest(createPaddingRequest(103, 103));
	}

	private FinnJournalposterRequestTo createRequest(JournalStatusCode journalStatusCode) {
		return createRequest(journalStatusCode, API_GSAK_ID);
	}

	private FinnJournalposterRequestTo createRequest(JournalStatusCode journalStatusCode, String sakId) {
		FinnJournalposterRequestTo requestTo = new FinnJournalposterRequestTo();
		requestTo.setFraDato("2019-01-01");
		requestTo.setGsakSakIds(Collections.singletonList(sakId));
		requestTo.setInkluderJournalStatus(Collections.singletonList(journalStatusCode));
		requestTo.setInkluderJournalpostType(List.of(JournalpostTypeCode.I, JournalpostTypeCode.U, JournalpostTypeCode.N));
		requestTo.setFoerste(1);
		return requestTo;
	}

	private FinnJournalposterRequestTo createPaddingRequest(int antallGsaker, int antallPsaker) {
		FinnJournalposterRequestTo requestTo = new FinnJournalposterRequestTo();
		requestTo.setFraDato("2019-01-01");
		requestTo.setGsakSakIds(IntStream.range(0, antallGsaker).mapToObj(i -> "gsak" + i).toList());
		requestTo.setPsakSakIds(IntStream.range(0, antallPsaker).mapToObj(i -> "psak" + i).toList());
		requestTo.setInkluderJournalStatus(List.of(JournalStatusCode.J));
		requestTo.setInkluderJournalpostType(List.of(JournalpostTypeCode.I, JournalpostTypeCode.U, JournalpostTypeCode.N));
		requestTo.setFoerste(1);
		return requestTo;
	}

	protected FinnJournalposterResponseTo finnJournalposterRest(FinnJournalposterRequestTo request) {
		FinnJournalposterResponseTo response = finnJournalposter(request, createHeadersWithServiceUserTokenAndRolesClaim(ROLE_CLAIM_TILGANG))
				.expectStatus().isOk()
				.expectBody(FinnJournalposterResponseTo.class)
				.returnResult().getResponseBody();
		assertThat(response).isNotNull();
		return response;
	}

	@Test
	void shouldRejectRequestWithoutToken() {
		finnJournalposter(new HttpHeaders())
				.expectStatus().isUnauthorized();
	}

	@Test
	void shouldRejectTokenWithoutRole() {
		finnJournalposter(createHeadersWithClientCredentialToken())
				.expectStatus().isUnauthorized();
	}

	@ParameterizedTest
	@ValueSource(strings = {"api_admin", "api_intern_safintern_extra"})
	void shouldRejectTokenWithWrongRole(String role) {
		finnJournalposter(createHeadersWithServiceUserTokenAndRolesClaim(role))
				.expectStatus().isUnauthorized();
	}

	@Test
	void shouldRejectTokenFromWrongIssuerEvenWithRequiredRole() {
		HttpHeaders headers = new HttpHeaders();
		headers.setBearerAuth(token("reststs", SERVICE_USER_ID, Map.of(ROLES, ROLE_CLAIM_TILGANG)));

		finnJournalposter(headers)
				.expectStatus().isUnauthorized();
	}

	@Test
	void shouldRejectBasicAuthentication() {
		finnJournalposter(createDefaultHeaders())
				.expectStatus().isUnauthorized();
	}

	private RestTestClient.ResponseSpec finnJournalposter(HttpHeaders headers) {
		FinnJournalposterRequestTo request = new FinnJournalposterRequestTo();
		request.setFraDato("2019-01-01");
		request.setGsakSakIds(List.of(API_GSAK_ID));
		request.setInkluderJournalStatus(List.of(FS));
		request.setInkluderJournalpostType(List.of(U));
		request.setFoerste(10);

		return finnJournalposter(request, headers);
	}

	private RestTestClient.ResponseSpec finnJournalposter(FinnJournalposterRequestTo request, HttpHeaders headers) {
		return restTestClient.post()
				.uri(FINNJOURNALPOSTER_PATH)
				.headers(requestHeaders -> requestHeaders.addAll(headers))
				.contentType(APPLICATION_JSON)
				.body(request)
				.exchange();
	}
}
