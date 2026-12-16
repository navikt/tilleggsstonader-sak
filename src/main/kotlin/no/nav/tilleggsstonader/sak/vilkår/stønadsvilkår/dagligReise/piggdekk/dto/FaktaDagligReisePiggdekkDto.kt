package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import java.math.BigDecimal

data class FaktaDagligReisePiggdekkDto(
    val vurderingBilligsteOblat: String,
    val typeOblat: TypeOblat?,
    val beløp: BigDecimal?,
    val begrunnelse: String?,
) {
    fun tilDomene() =
        FaktaDagligReisePiggdekk(
            vurderingBilligsteOblat = vurderingBilligsteOblat,
            typeOblat = typeOblat,
            beløp = beløp,
            begrunnelse = begrunnelse,
        )
}
