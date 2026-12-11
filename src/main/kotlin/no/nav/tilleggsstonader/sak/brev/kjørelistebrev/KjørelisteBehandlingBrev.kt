package no.nav.tilleggsstonader.sak.brev.kjørelistebrev

import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.SporbarUtils
import org.springframework.data.annotation.Id
import org.springframework.data.relational.core.mapping.Table
import java.time.LocalDateTime

@Table("kjoreliste_behandling_brev")
data class KjørelisteBehandlingBrevMetadata(
    @Id
    val behandlingId: BehandlingId,
    val begrunnelse: String? = null,
    val opprettetTid: LocalDateTime = SporbarUtils.now(),
)

data class KjørelisteBehandlingBrev(
    val pdf: ByteArray,
    val metadata: KjørelisteBehandlingBrevMetadata,
)
