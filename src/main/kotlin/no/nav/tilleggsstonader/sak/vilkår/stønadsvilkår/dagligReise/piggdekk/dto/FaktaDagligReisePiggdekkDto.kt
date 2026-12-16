package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import java.math.BigDecimal

data class FaktaDagligReisePiggdekkDto(
    val aktivitetId: VilkårperiodeGlobalId,
    val vurderingBilligsteOblat: String,
    val typeOblat: TypeOblat?,
    val beløp: BigDecimal?,
    val begrunnelse: String?,
    val aktivitetType: String? = null,
) {
    fun tilDomene() =
        FaktaDagligReisePiggdekk(
            aktivitetId = aktivitetId,
            vurderingBilligsteOblat = vurderingBilligsteOblat,
            typeOblat = typeOblat,
            beløp = beløp,
            begrunnelse = begrunnelse,
        )
}
