package no.nav.dokarkiv.core.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema
public enum Fagsaksystem {
    FS38,
    FS36,
    UFM,
    OEBS,
    OB36,
    /// Arena
    AO01,
    AO11,
    /// Infotrygd
    IT01,
    /// Pesys
    PP01,
    K9,
    /// Bidrag
    BISYS,
    BA,
    EF,
    KONT,
    SUPSTONAD,
    OMSORGSPENGER,
    HJELPEMIDLER,
    BARNEBRILLER,
    /// Etterlatteytelser barn
    EY,
    /// Produktområde AAP
    KELVIN,
    DAGPENGER,
    /// Yrkesskade
    KOMPYS,
	/// WATSON - fagsystem for Nav Kontroll
	WATSON,
    NEESSI,
    TILLEGGSSTONADER,
    ARBEIDSOPPFOLGING,
    TILTAKSPENGER,
    TILTAKSADMINISTRASJON,
    /// Inkluderende arbeidsliv
    FIA,
    /// @deprecated 21.12.2026 Erstattes av TISJU  Fagsystem for ortopediske hjelpemidler
    @Deprecated
    HELT,
    /// @deprecated 21.12.2026 Erstattes av TISJU Fagsystem for diverse hjelpemidler
    @Deprecated
    SUPERHELT,
    /// Fagsystem for å saksbehandling av ungdomsprogramytelsen
    UNG_SAK,
    /// Identstyring, ifm avvikling av Remedy migreres dokumentasjon til Joark
    REMEDY,
    /// Arbeidsgiver kan sende inn søknad om tilskudd til EKSPERTBISTAND og se svaret på søknaden.
    EKSPERTBISTAND,
    /// Fagsystem for sykepenger
    SPEIL,
    /// Grunnstønad og hjelpestønad
    GRUNN_OG_HJELP,
    /// Fagsystem for saksbehandling av frivillig yrkesskadetrygd og sykepengeforsikring (forsikringer)
    FORTUNA,
    // Fagsystem for hjelpemidler og helsetjenester for Velferdsavdelingen i NAV. Hører til kapittel 10-7
    TISJU
}
