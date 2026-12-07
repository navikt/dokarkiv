package no.nav.dokarkiv.hentjournalsakinfo;

import no.nav.dokarkiv.core.AbstractRestIT;
import no.nav.dokarkiv.core.CoreConfig;
import no.nav.dokarkiv.core.domain.entities.Journalpost;
import no.nav.dokarkiv.core.repository.DokumentInfoRepository;
import no.nav.dokarkiv.core.security.LdapConfig;
import no.nav.dokarkiv.core.stelvio.RequestContextSetter;
import no.nav.dokarkiv.core.stelvio.SimpleRequestContext;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.UUID;

import static no.nav.dokarkiv.core.util.TestDataUtils.KANAL_REFERANSE_ID;
import static no.nav.dokarkiv.core.util.TestdataFactory.createFerdigstiltJournalpostWithHoveddokument;
import static no.nav.dokarkiv.core.util.TestdataFactory.generateInnsynWithDescription;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@SpringBootTest(
		webEnvironment = RANDOM_PORT,
		classes = {CoreConfig.class, HentJournalsakinfoConfig.class, LdapConfig.class},
		properties = {"spring.main.allow-bean-definition-overriding=true"}
)
@ActiveProfiles({"itest", "wiremock", "ldap"})
@AutoConfigureRestTestClient
public abstract class AbstractHentjournalsakinfoItest extends AbstractRestIT {


	protected static final String USERNAME = "srvsaf";
	protected static final String PASSWORD = "hemmelig";

	@Autowired
	protected RestTestClient restTestClient;

	@Autowired
	protected DokumentInfoRepository dokumentInfoRepository;

	@BeforeEach
	public void setUpItest() {
		entityManager.createNativeQuery(
				"""
						DROP ALIAS IF EXISTS TO_NUMBER; 
										CREATE ALIAS TO_NUMBER AS 
										'Long to_number(String s) {return s != null ? Long.valueOf(s) : null;
										}'
						""").executeUpdate();
		entityManager.createNativeQuery("ALTER SEQUENCE seq_sak RESTART WITH 1").executeUpdate();
		RequestContextSetter.setRequestContext(new SimpleRequestContext.Builder()
				.userId("itestuser")
				.componentId("itest")
				.build());
	}

	protected Journalpost createUniqueJournalpost() {
		Journalpost journalpostWithHoveddokument = createFerdigstiltJournalpostWithHoveddokument();
		journalpostWithHoveddokument.setKanalReferanseId(KANAL_REFERANSE_ID + UUID.randomUUID());
		return journalpostWithHoveddokument;
	}

	protected void populateInnsyn() {
		generateInnsynWithDescription().forEach(entityManager::persist);
	}
}
