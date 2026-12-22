package no.nav.tilleggsstonader.sak.brev.kjørelistebrev

import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.InsertUpdateRepository
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.RepositoryInterface
import org.springframework.stereotype.Repository

@Repository
interface KjørelisteBehandlingBrevRepository :
    RepositoryInterface<LagretKjørelisteBehandlingBrev, BehandlingId>,
    InsertUpdateRepository<LagretKjørelisteBehandlingBrev> {
    fun findByBehandlingId(behandlingId: BehandlingId): LagretKjørelisteBehandlingBrev?
}
