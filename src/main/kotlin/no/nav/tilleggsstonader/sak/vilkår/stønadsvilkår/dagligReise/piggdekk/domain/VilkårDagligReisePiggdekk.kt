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
    val fakta: FaktaDagligReisePiggdekk?,
    /** globalId til privat bil-vilkåret piggdekkavgiften gjelder */
    val privatBilVilkårGlobalId: VilkårGlobalId,
    val slettetKommentar: String? = null,
) : Periode<LocalDate>,
    Mergeable<LocalDate, VilkårDagligReisePiggdekk> {
    init {
        validatePeriode()
        validerFaktaMotResultat()
    }

    override fun merge(other: VilkårDagligReisePiggdekk): VilkårDagligReisePiggdekk =
        this.copy(fom = minOf(this.fom, other.fom), tom = maxOf(this.tom, other.tom))

    private fun validerFaktaMotResultat() {
        if (resultat == Vilkårsresultat.OPPFYLT) {
            brukerfeilHvis(fakta == null) {
                "Type oblat, beløp og vurdering må fylles ut når bruker har nødvendige utgifter til piggdekkavgift"
            }
        } else {
            brukerfeilHvis(fakta != null) {
                "Fakta for piggdekkavgift skal ikke fylles ut når bruker ikke har nødvendige utgifter"
            }
        }
    }
}
