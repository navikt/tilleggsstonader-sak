package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.VilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.FaktaDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.VilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.tilDto

object VilkårDagligReisePiggdekkDtoMapper {
    fun VilkårDagligReisePiggdekk.tilDto(aktivitetType: String?) =
        VilkårDagligReisePiggdekkDto(
            id = this.id,
            behandlingId = this.behandlingId,
            vilkårType = VilkårType.DAGLIG_REISE_PIGGDEKK,
            fom = this.fom,
            tom = this.tom,
            resultat = this.resultat,
            status = this.status,
            delvilkårsett = this.delvilkårsett.map { it.tilDto() },
            fakta = this.fakta.tilDto(aktivitetType),
            slettetKommentar = this.slettetKommentar,
        )

    private fun FaktaDagligReisePiggdekk.tilDto(aktivitetType: String?) =
        FaktaDagligReisePiggdekkDto(
            aktivitetId = aktivitetId,
            vurderingBilligsteOblat = vurderingBilligsteOblat,
            typeOblat = typeOblat,
            beløp = beløp,
            begrunnelse = begrunnelse,
            aktivitetType = aktivitetType,
        )
}
