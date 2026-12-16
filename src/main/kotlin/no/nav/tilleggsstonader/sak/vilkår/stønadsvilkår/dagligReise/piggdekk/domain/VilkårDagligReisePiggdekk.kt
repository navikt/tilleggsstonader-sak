package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain

import no.nav.tilleggsstonader.kontrakter.felles.Mergeable
import no.nav.tilleggsstonader.kontrakter.felles.Periode
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Delvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import java.math.BigDecimal
import java.time.LocalDate

data class VilkårDagligReisePiggdekk(
    val id: VilkårId = VilkårId.random(),
    val globalId: VilkårGlobalId? = VilkårGlobalId.random(),
    val behandlingId: BehandlingId,
    override val fom: LocalDate,
    override val tom: LocalDate,
    val resultat: Vilkårsresultat,
    val status: VilkårStatus?,
    val delvilkårsett: List<Delvilkår>,
    val fakta: FaktaDagligReisePiggdekk,
    val slettetKommentar: String? = null,
) : Periode<LocalDate>,
    Mergeable<LocalDate, VilkårDagligReisePiggdekk> {
    init {
        validatePeriode()
        validerBeløp()
    }

    override fun merge(other: VilkårDagligReisePiggdekk): VilkårDagligReisePiggdekk =
        this.copy(fom = minOf(this.fom, other.fom), tom = maxOf(this.tom, other.tom))

    private fun validerBeløp() {
        val beløp = fakta.beløp ?: return

        brukerfeilHvis(beløp <= BigDecimal.ZERO) {
            "Beløp for piggdekkavgift må være større enn 0"
        }
        brukerfeilHvis(beløp > MAKS_BELØP) {
            "Beløp for piggdekkavgift kan ikke overstige $MAKS_BELØP"
        }
    }

    companion object {
        val MAKS_BELØP: BigDecimal = BigDecimal(1400)
    }
}
