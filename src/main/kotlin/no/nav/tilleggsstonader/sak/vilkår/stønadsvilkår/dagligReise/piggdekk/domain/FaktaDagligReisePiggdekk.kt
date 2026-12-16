package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import java.math.BigDecimal

data class FaktaDagligReisePiggdekk(
    val vurderingBilligsteOblat: String,
    val typeOblat: TypeOblat?,
    val beløp: BigDecimal?,
    val begrunnelse: String?,
)
