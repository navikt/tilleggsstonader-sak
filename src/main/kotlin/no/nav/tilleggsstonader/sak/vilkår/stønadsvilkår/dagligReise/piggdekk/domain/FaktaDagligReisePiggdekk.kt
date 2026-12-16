package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import java.math.BigDecimal

data class FaktaDagligReisePiggdekk(
    val aktivitetId: VilkårperiodeGlobalId,
    val vurderingBilligsteOblat: String,
    val typeOblat: TypeOblat?,
    val beløp: BigDecimal?,
    val begrunnelse: String?,
)
