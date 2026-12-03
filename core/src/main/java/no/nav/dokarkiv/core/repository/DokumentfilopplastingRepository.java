package no.nav.dokarkiv.core.repository;

import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DokumentfilopplastingRepository extends HibernateRepository<Dokumentfilopplasting>, BaseJpaRepository<Dokumentfilopplasting, UUID> {
	boolean existsByEksternDokumentReferanseId(String eksternDokumentReferanseId);
	Dokumentfilopplasting findByEksternDokumentReferanseId(String eksternDokumentReferanseId);
	List<Dokumentfilopplasting> findAllByDokumentfilIdIn(Collection<UUID> dokumentfilIder);
}
