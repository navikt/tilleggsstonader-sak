package no.nav.tilleggsstonader.sak.behandling.vent

import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.InsertUpdateRepository
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.RepositoryInterface
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface SettPåVentRepository :
    RepositoryInterface<SettPåVent, UUID>,
    InsertUpdateRepository<SettPåVent> {
    fun findByBehandlingIdAndAktivIsTrue(behandlingId: BehandlingId): SettPåVent?

    // language=PostgreSQL
    @Query(
        """SELECT spv.*
           FROM sett_pa_vent spv
           JOIN behandling b ON b.id = spv.behandling_id
           WHERE spv.behandling_id IN (:behandlingIder)
             AND spv.aktiv = TRUE
             AND b.status = 'SATT_PÅ_VENT'""",
    )
    fun finnAktivePåVentForBehandlingIder(behandlingIder: Collection<BehandlingId>): List<SettPåVent>
}
