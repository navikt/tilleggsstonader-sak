package no.nav.tilleggsstonader.sak.brev.kjørelistebrev

import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.InsertUpdateRepository
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.RepositoryInterface
import org.springframework.stereotype.Repository

@Repository
interface KjørelisteBehandlingBrevRepository :
    RepositoryInterface<KjørelisteBehandlingBrevMetadata, BehandlingId>,
    InsertUpdateRepository<KjørelisteBehandlingBrevMetadata> {
    fun findByBehandlingId(behandlingId: BehandlingId): KjørelisteBehandlingBrevMetadata?
}
