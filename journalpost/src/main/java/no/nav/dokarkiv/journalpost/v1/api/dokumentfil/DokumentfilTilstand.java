package no.nav.dokarkiv.journalpost.v1.api.dokumentfil;

import io.swagger.v3.oas.annotations.media.Schema;

public enum DokumentfilTilstand {
	@Schema(description = "Dokumentfil er under opplasting")
	UNDER_OPPLASTING,
	@Schema(description = "Dokumentfil er lastet opp OK til mellomlager")
	LASTET_OPP,
	@Schema(description = "Dokumentfil har blitt tilknyttet journalpost og er klar til arkivering")
	ARKIVERES,
	@Schema(description = "Dokumentfil har blitt arkivert")
	ARKIVERT,
	@Schema(description = "Dokumentfil har feilet")
	FEILET
}
