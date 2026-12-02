package no.nav.dokarkiv.core.repository;

import no.nav.dokarkiv.core.domain.entities.Dokumentfilopplasting;

import java.util.UUID;

public interface DokumentfilopplastingTestRepository extends HibernateRepository<Dokumentfilopplasting>, BaseJpaTestRepository<Dokumentfilopplasting, UUID> {
	Dokumentfilopplasting findByEksternDokumentReferanseId(String eksternDokumentReferanseId);
}
