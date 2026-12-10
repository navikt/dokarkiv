package no.nav.dokarkiv.core.domain.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import no.nav.dokarkiv.core.domain.AbstractPersistentDomainObject;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder(toBuilder = true)
@Table(name = "T_AVLEVERING_SAK_REL")
public class AvleveringSakRelasjon extends AbstractPersistentDomainObject {

	private static final String AVLEVERING_SAK_REL_SEQ_GENERATOR = "AVLEVERING_SAK_REL_SEQ_GENERATOR";

	@Id
	@GeneratedValue(
			strategy = GenerationType.SEQUENCE,
			generator = AVLEVERING_SAK_REL_SEQ_GENERATOR
	)
	@SequenceGenerator(name = AVLEVERING_SAK_REL_SEQ_GENERATOR,
			sequenceName = "T_AVLEVERING_SAK_REL_SEQ", allocationSize = 1
	)
	@Column(name = "avlevering_sak_rel_id", nullable = false)
	private Long avleveringSakRelId;

	@JsonIgnore
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "avlevering_id", nullable = false)
	private Avlevering avlevering;


	@JsonIgnore
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "sak_id", nullable = false)
	private Sak sak;
}