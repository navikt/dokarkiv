package no.nav.dokarkiv.hentjournalsakinfo;

import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkiv.hentjournalsakinfo.rjoark900.FinnJournalposterRequestTo;
import no.nav.dokarkiv.hentjournalsakinfo.rjoark900.FinnJournalposterResponseTo;
import no.nav.dokarkiv.hentjournalsakinfo.rjoark900.FinnJournalposterService;
import no.nav.security.token.support.core.api.ProtectedWithClaims;
import org.slf4j.Logger;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static no.nav.dokarkiv.core.security.SporingHandlerInterceptor.ISSUER_AZUREV2;
import static no.nav.dokarkiv.hentjournalsakinfo.HentJournalsakinfoV1Controller.ROLE_CLAIM_TILGANG;

@Slf4j
@Validated
@RestController
@RequestMapping("/hentjournalsakinfo/v1")
@ProtectedWithClaims(issuer = ISSUER_AZUREV2, claimMap = {"roles=" + ROLE_CLAIM_TILGANG})
public class HentJournalsakinfoV1Controller {

	public static final String ROLE_CLAIM_TILGANG = "api_intern_safintern";

	private final FinnJournalposterService finnJournalposterService;

	public HentJournalsakinfoV1Controller(FinnJournalposterService finnJournalposterService) {
		this.finnJournalposterService = finnJournalposterService;
	}

	@Transactional(readOnly = true)
	@PostMapping(value = "/finnjournalposter")
	public FinnJournalposterResponseTo finnJournalposter(@RequestBody FinnJournalposterRequestTo finnJournalposterRequestTo) {
		return getFinnJournalposterResponseTo(finnJournalposterRequestTo, log, finnJournalposterService);
	}

	public static FinnJournalposterResponseTo getFinnJournalposterResponseTo(@RequestBody FinnJournalposterRequestTo finnJournalposterRequestTo, Logger log, FinnJournalposterService finnJournalposterService) {
		List<String> gsakSakIds = finnJournalposterRequestTo.getGsakSakIds();
		List<String> psakSakIds = finnJournalposterRequestTo.getPsakSakIds();
		log.info("rjoark900 finner journalposter med antall_gsak_ids={}, antall_psak_ids={}, request={}.",
				gsakSakIds == null ? 0 : gsakSakIds.size(),
				psakSakIds == null ? 0 : psakSakIds.size(),
				finnJournalposterRequestTo);

		FinnJournalposterResponseTo finnJournalposterResponseTo = finnJournalposterService.finnJournalposter(finnJournalposterRequestTo);
		log.info("rjoark900 fant og returnerer {} journalposter med request={}.", finnJournalposterResponseTo.getTilgangJournalposter().size(), finnJournalposterRequestTo);

		return finnJournalposterResponseTo;
	}
}
