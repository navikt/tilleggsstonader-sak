package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.VilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.FaktaDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.VilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.tilDto

object VilkårDagligReisePiggdekkDtoMapper {
    fun VilkårDagligReisePiggdekk.tilDto() =
        VilkårDagligReisePiggdekkDto(
            id = this.id,
            behandlingId = this.behandlingId,
            vilkårType = VilkårType.DAGLIG_REISE_PIGGDEKK,
            fom = this.fom,
            tom = this.tom,
            resultat = this.resultat,
            status = this.status,
            delvilkårsett = this.delvilkårsett.map { it.tilDto() },
            fakta = this.fakta?.tilDto(),
            privatBilVilkårGlobalId = this.privatBilVilkårGlobalId,
            slettetKommentar = this.slettetKommentar,
        )

    private fun FaktaDagligReisePiggdekk.tilDto() =
        FaktaDagligReisePiggdekkDto(
            vurderingBilligsteOblat = vurderingBilligsteOblat,
            typeOblat = typeOblat,
            beløp = beløp,
        )
}
