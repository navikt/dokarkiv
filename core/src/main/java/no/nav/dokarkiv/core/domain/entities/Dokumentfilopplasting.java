package no.nav.dokarkiv.core.domain.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.UUID;

import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.ARKIVERES;
import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.ARKIVERT;
import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.UNDER_OPPLASTING;
import static no.nav.dokarkiv.core.domain.codes.DokumentfilopplastingTilstand.LASTET_OPP;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "T_DOKUMENT_FIL_OPPLASTING")
public class Dokumentfilopplasting {

	@Id
	@Column(name = "dokument_fil_id", nullable = false, length = 128)
	@JdbcTypeCode(SqlTypes.CHAR)
	private UUID dokumentfilId;

	@Column(name = "ekstern_dokument_referanse_id", nullable = false, length = 512)
	private String eksternDokumentReferanseId;

	@Column(name = "sha256_sjekksum")
	private byte[] sha256Sjekksum;

	@Column(name = "crc32c_sjekksum", nullable = false)
	private byte[] crc32cSjekksum;

	@Column(name = "media_type", nullable = false, length = 128)
	private String mediaType;

	@Setter
	@Enumerated(EnumType.STRING)
	@Column(name = "tilstand", nullable = false, length = 128)
	private DokumentfilopplastingTilstand tilstand;

	@Column(name = "opprettet_kilde_navn", nullable = false, length = 512)
	private String opprettetKildeNavn;

	@CreationTimestamp
	@Column(name = "dato_opprettet", nullable = false)
	private LocalDateTime datoOpprettet;

	@Column(name = "endret_kilde_navn", length = 512)
	private String endretKildeNavn;

	@UpdateTimestamp
	@Column(name = "dato_endret")
	private LocalDateTime datoEndret;

	@Column(name = "dato_klient_lease", nullable = false)
	private LocalDateTime datoKlientLease;

	@Column(name = "opplasting_url", length = 4000)
	private String opplastingUrl;

	@Version
	@Column(name = "versjon", nullable = false)
	private Long versjon;

	@Column(name = "antall_bytes")
	private Long antallBytes;

	@Column(name = "dato_lastet_opp")
	private LocalDateTime datoLastetOpp;

	@Column(name = "dato_arkivert")
	private LocalDateTime datoArkivert;

	@Column(name = "forsok", nullable = false)
	private int forsok;

	public Dokumentfilopplasting(UUID dokumentfilId,
								 String eksternDokumentReferanseId,
								 String mediaType,
								 byte[] crc32cSjekksum,
								 String opprettetKildeNavn,
								 LocalDateTime datoKlientLease) {
		this(dokumentfilId, eksternDokumentReferanseId, mediaType, crc32cSjekksum, opprettetKildeNavn, datoKlientLease, null, null);
	}

	public Dokumentfilopplasting(UUID dokumentfilId,
								 String eksternDokumentReferanseId,
								 String mediaType,
								 byte[] crc32cSjekksum,
								 String opprettetKildeNavn,
								 LocalDateTime datoKlientLease,
								 String opplastingUrl,
								 Long antallBytes) {
		this.dokumentfilId = dokumentfilId;
		this.eksternDokumentReferanseId = eksternDokumentReferanseId;
		this.mediaType = mediaType;
		this.crc32cSjekksum = crc32cSjekksum;
		this.tilstand = UNDER_OPPLASTING;
		this.opprettetKildeNavn = opprettetKildeNavn;
		this.datoKlientLease = datoKlientLease;
		this.antallBytes = antallBytes;
		this.opplastingUrl = opplastingUrl;
	}

	public void markerLastetOpp(long antallBytes,
								byte[] sha256Sjekksum,
								LocalDateTime datoLastetOpp,
								String endretKildeNavn) {
		this.tilstand = LASTET_OPP;
		this.antallBytes = antallBytes;
		this.sha256Sjekksum = sha256Sjekksum;
		this.datoLastetOpp = datoLastetOpp;
		this.endretKildeNavn = endretKildeNavn;
	}

	public void markerArkiveres(String endretKildeNavn) {
		if (!erLastetOpp()) {
			throw new IllegalStateException(String.format("dokumentfilId=%s kan ikke arkiveres med tilstand=%s", dokumentfilId, tilstand));
		}
		this.tilstand = ARKIVERES;
		this.endretKildeNavn = endretKildeNavn;
	}

	public void fullfoerDirekteOpplasting(LocalDateTime datoLastetOpp, String endretKildeNavn) {
		if (!erUnderOpplasting()) {
			throw new IllegalStateException(String.format("dokumentfilId=%s kan ikke fullføres med tilstand=%s", dokumentfilId, tilstand));
		}
		this.tilstand = LASTET_OPP;
		this.datoLastetOpp = datoLastetOpp;
		this.endretKildeNavn = endretKildeNavn;
	}

	public boolean harSammeCrc32cSjekksum(byte[] annenCrc32cSjekksum) {
		return Arrays.equals(this.crc32cSjekksum, annenCrc32cSjekksum);
	}

	public boolean erUnderOpplasting() {
		return this.tilstand == UNDER_OPPLASTING;
	}

	public boolean erLastetOpp() {
		return this.tilstand == LASTET_OPP;
	}

	public boolean erBruktAvJournalpost() {
		return this.tilstand == ARKIVERES || this.tilstand == ARKIVERT;
	}
}
