package no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall

import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.integrasjonstest.Testklient
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.LagreVilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.SlettVilkårDagligReisePiggdekkResultatDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.SlettVilkårRequestDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.VilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelstrukturDto

class VilkårDagligReisePiggdekkKall(
    private val testklient: Testklient,
) {
    fun hentVilkår(behandlingId: BehandlingId): List<VilkårDagligReisePiggdekkDto> = apiRespons.hentVilkår(behandlingId).expectOkWithBody()

    fun opprettVilkår(
        behandlingId: BehandlingId,
        dto: LagreVilkårDagligReisePiggdekkDto,
    ): VilkårDagligReisePiggdekkDto = apiRespons.opprettVilkår(behandlingId, dto).expectOkWithBody()

    fun oppdaterVilkår(
        lagreVilkår: LagreVilkårDagligReisePiggdekkDto,
        vilkårId: VilkårId,
        behandlingId: BehandlingId,
    ): VilkårDagligReisePiggdekkDto = apiRespons.oppdaterVilkår(lagreVilkår, vilkårId, behandlingId).expectOkWithBody()

    fun slettVilkår(
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
        dto: SlettVilkårRequestDto,
    ): SlettVilkårDagligReisePiggdekkResultatDto = apiRespons.slettVilkår(behandlingId, vilkårId, dto).expectOkWithBody()

    fun regler(): RegelstrukturDto = apiRespons.regler().expectOkWithBody()

    val apiRespons = VilkårDagligReisePiggdekkApi()

    inner class VilkårDagligReisePiggdekkApi {
        fun hentVilkår(behandlingId: BehandlingId) = testklient.get("/api/vilkar/daglig-reise/piggdekk/$behandlingId")

        fun opprettVilkår(
            behandlingId: BehandlingId,
            dto: LagreVilkårDagligReisePiggdekkDto,
        ) = testklient.post("/api/vilkar/daglig-reise/piggdekk/$behandlingId", dto)

        /**
         * Sender en vilkårlig body, for å teste forespørsler som ikke lar seg uttrykke med [LagreVilkårDagligReisePiggdekkDto].
         */
        fun opprettVilkår(
            behandlingId: BehandlingId,
            body: Map<String, Any?>,
        ) = testklient.post("/api/vilkar/daglig-reise/piggdekk/$behandlingId", body)

        fun oppdaterVilkår(
            lagreVilkår: LagreVilkårDagligReisePiggdekkDto,
            vilkårId: VilkårId,
            behandlingId: BehandlingId,
        ) = testklient.put("/api/vilkar/daglig-reise/piggdekk/$behandlingId/$vilkårId", lagreVilkår)

        fun slettVilkår(
            behandlingId: BehandlingId,
            vilkårId: VilkårId,
            dto: SlettVilkårRequestDto,
        ) = testklient.delete("/api/vilkar/daglig-reise/piggdekk/$behandlingId/$vilkårId", dto)

        fun regler() = testklient.get("/api/vilkar/daglig-reise/piggdekk/regler")
    }
}
