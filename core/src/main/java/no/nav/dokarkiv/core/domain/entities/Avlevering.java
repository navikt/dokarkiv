package no.nav.dokarkiv.core.domain.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import no.nav.dokarkiv.core.domain.AbstractPersistentVersionedDomainObject;
import no.nav.dokarkiv.core.domain.codes.AvleveringStatusCode;

import java.util.HashSet;
import java.util.Set;

import static jakarta.persistence.CascadeType.DETACH;
import static jakarta.persistence.CascadeType.MERGE;
import static jakarta.persistence.CascadeType.PERSIST;
import static jakarta.persistence.CascadeType.REMOVE;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder(toBuilder = true)
@Table(name = "T_AVLEVERING")
public class Avlevering extends AbstractPersistentVersionedDomainObject {

	private static final String AVLEVERING_SEQ_GENERATOR = "AVLEVERING_SEQ_GENERATOR";

	@Id
	@GeneratedValue(
			strategy = GenerationType.SEQUENCE,
			generator = AVLEVERING_SEQ_GENERATOR
	)
	@SequenceGenerator(name = AVLEVERING_SEQ_GENERATOR,
			sequenceName = "T_AVLEVERING_SEQ", allocationSize = 1
	)
	@Column(name = "avlevering_id", nullable = false)
	private Long avleveringId;

	@Column(name = "avlevering_saksnr", nullable = false, length = 128)
	private String avleveringSakNr;

	@Builder.Default
	@OneToMany(mappedBy = "avlevering", cascade = {PERSIST, MERGE, REMOVE, DETACH})
	private Set<AvleveringSakRelasjon> avleveringSakRelasjon = new HashSet<>();

	@Enumerated(EnumType.STRING)
	@Column(name = "k_avlevering_status", nullable = false, length = 128)
	private AvleveringStatusCode avleveringStatusCode;

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;

		if (!(o instanceof Avlevering other))
			return false;

		return avleveringId != null &&
				avleveringId.equals(other.avleveringId);
	}

	@Override
	public int hashCode() {
		return getClass().hashCode();
	}
}
