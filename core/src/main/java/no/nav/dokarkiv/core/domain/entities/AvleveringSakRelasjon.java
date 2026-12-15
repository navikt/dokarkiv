package no.nav.dokarkiv.core.domain.entities;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import no.nav.dokarkiv.core.domain.AbstractPersistentDomainObject;

import java.util.Objects;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder(toBuilder = true)
@Table(name = "T_AVLEVERING_SAK_REL")
public class AvleveringSakRelasjon extends AbstractPersistentDomainObject {

	@EmbeddedId
	private AvleveringSakRelasjonId avleveringSakRelId;

	@MapsId("avleveringId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "avlevering_id", nullable = false)
	private Avlevering avlevering;


	@MapsId("sakId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "sak_id", nullable = false)
	private Sak sak;

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;

		if (!(o instanceof AvleveringSakRelasjon other))
			return false;

		return avleveringSakRelId != null &&
				avleveringSakRelId.equals(other.avleveringSakRelId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(getClass().hashCode());
	}

	public AvleveringSakRelasjon(Sak sak, Avlevering avlevering) {
		this.sak = sak;
		this.avlevering = avlevering;
		this.avleveringSakRelId =
				new AvleveringSakRelasjonId(sak.getSakId(), avlevering.getAvleveringId());
	}
}