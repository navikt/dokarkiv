package no.nav.dokarkiv.core.domain.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class AvleveringSakRelasjonId {

	@Column(name = "sak_id", nullable = false)
	private Long sakId;

	@Column(name = "avlevering_id", nullable = false)
	private Long avleveringId;
}
