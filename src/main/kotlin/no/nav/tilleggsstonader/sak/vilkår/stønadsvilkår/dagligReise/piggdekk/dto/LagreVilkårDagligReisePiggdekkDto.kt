package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.LagreVilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.LagreVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SvarOgBegrunnelseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import java.time.LocalDate

data class LagreVilkårDagligReisePiggdekkDto(
    val fom: LocalDate,
    val tom: LocalDate,
    val svar: Map<RegelId, SvarOgBegrunnelseDto>,
    val fakta: FaktaDagligReisePiggdekkDto?,
    val privatBilVilkårGlobalId: VilkårGlobalId,
) : LagreVilkår {
    fun tilDomene() =
        LagreVilkårDagligReisePiggdekk(
            fom = fom,
            tom = tom,
            svar = svar.mapValues { it.value.tilDomene() },
            fakta = fakta?.tilDomene(),
            privatBilVilkårGlobalId = privatBilVilkårGlobalId,
        )
}
