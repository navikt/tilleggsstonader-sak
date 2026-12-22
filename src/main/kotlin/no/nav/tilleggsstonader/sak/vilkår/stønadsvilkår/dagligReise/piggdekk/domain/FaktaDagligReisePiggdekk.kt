package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import java.math.BigDecimal

data class FaktaDagligReisePiggdekk(
    val vurderingBilligsteOblat: String,
    val typeOblat: TypeOblat,
    val beløp: BigDecimal,
) {
    init {
        brukerfeilHvis(vurderingBilligsteOblat.isBlank()) {
            "Vurdering av billigste oblatalternativ må fylles ut"
        }
        brukerfeilHvis(beløp <= BigDecimal.ZERO) {
            "Beløp for piggdekkavgift må være større enn 0"
        }
    }
}
