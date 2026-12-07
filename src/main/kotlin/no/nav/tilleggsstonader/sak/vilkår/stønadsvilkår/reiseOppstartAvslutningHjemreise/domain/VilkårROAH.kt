package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.kontrakter.felles.Mergeable
import no.nav.tilleggsstonader.kontrakter.felles.Periode
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvisIkke
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårAktivitetValidering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Delvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeAktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Et vilkår for reise oppstart, avslutning og hjemreise er enten en reise ([VilkårReise])
 * eller et paraplyvilkår for midlertidig bosted ([VilkårMidlertidigBosted]). Alle reiser hører til et paraplyvilkår.
 */
sealed interface VilkårROAH : Periode<LocalDate> {
    val id: VilkårId
    val globalId: VilkårGlobalId?
    override val fom: LocalDate
    override val tom: LocalDate
    val resultat: Vilkårsresultat
    val status: VilkårStatus?
    val delvilkårsett: List<Delvilkår>
    val slettetKommentar: String?

    val erSlettet: Boolean get() = status == VilkårStatus.SLETTET
}

/**
 * Paraplyvilkåret for en periode hvor bruker bor midlertidig borte, med reisene som hører til det.
 * Reisene arver behandling og aktivitet fra paraplyvilkåret. [reiser] kan inneholde slettede reiser.
 */
data class VilkårMidlertidigBosted(
    override val id: VilkårId = VilkårId.random(),
    override val globalId: VilkårGlobalId = VilkårGlobalId.random(),
    val behandlingId: BehandlingId,
    val aktivitetId: VilkårperiodeGlobalId,
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val resultat: Vilkårsresultat,
    override val status: VilkårStatus?,
    override val delvilkårsett: List<Delvilkår>,
    val fakta: FaktaMidlertidigBosted,
    override val slettetKommentar: String? = null,
    val reiser: List<VilkårReise> = emptyList(),
) : VilkårROAH {
    init {
        validatePeriode()
        validerAntallHjemreiser()
        brukerfeilHvisIkke(alleReiserErInnenforPerioden()) {
            "Alle reiser må være innenfor perioden hvor bruker bor borte. Endre perioden eller reisen."
        }
        feilHvis(reiser.any { it.paraplyvilkåretsResultat != resultat }) {
            "Reisene har en utdatert kopi av resultatet til paraplyvilkåret"
        }
    }

    /** Tar over reisene til [eksisterende] og oppdaterer kopien deres av resultatet til dette paraplyvilkåret. */
    fun medReiserFra(eksisterende: VilkårMidlertidigBosted?): VilkårMidlertidigBosted =
        copy(reiser = eksisterende?.reiser.orEmpty().map { it.copy(paraplyvilkåretsResultat = resultat) })

    fun oppfylteReiser(): List<VilkårReise> = reiser.filter { it.resultat == Vilkårsresultat.OPPFYLT }

    fun harAktiveReiser(): Boolean = reiser.any { !it.erSlettet }

    fun alleReiserErInnenforPerioden(): Boolean = reiser.filterNot { it.erSlettet }.all { inneholder(it) }

    fun overlapperMed(annet: VilkårMidlertidigBosted): Boolean =
        annet.id != id && !annet.erSlettet && annet.aktivitetId == aktivitetId && overlapper(annet)

    /** Legger til reisen, eller erstatter den hvis den finnes fra før. [init] sjekker at den er innenfor perioden. */
    fun medReise(reise: VilkårReise): VilkårMidlertidigBosted {
        feilHvis(erSlettet) { "Paraplyvilkåret er slettet" }
        return copy(reiser = reiser.filter { it.id != reise.id } + reise)
    }

    /**
     * [eksisterende] er paraplyvilkåret slik det er lagret, eller null når det opprettes.
     */
    fun valider(
        aktivitet: VilkårperiodeAktivitet?,
        paraplyvilkårIBehandlingen: List<VilkårMidlertidigBosted>,
        eksisterende: VilkårMidlertidigBosted?,
    ) {
        VilkårAktivitetValidering.validerAktivitetOppfyltHeleVilkåret(aktivitet = aktivitet, vilkårsperiode = this)
        brukerfeilHvis(paraplyvilkårIBehandlingen.any { overlapperMed(it) }) {
            "Perioden hvor bruker bor borte overlapper med en annen periode hvor bruker bor borte på samme aktivitet"
        }
        feilHvis(eksisterende != null && eksisterende.aktivitetId != aktivitetId) {
            "Kan ikke endre aktiviteten til et paraplyvilkår"
        }
    }

    fun validerKanSlettes() {
        brukerfeilHvis(harAktiveReiser()) {
            "Perioden hvor bruker bor borte har reiser knyttet til seg og kan ikke slettes. Slett reisene først."
        }
    }

    private fun validerAntallHjemreiser() {
        if (resultat != Vilkårsresultat.OPPFYLT) return
        brukerfeilHvis(fakta.antallHjemreiserOrdinærKvote == null) {
            "Antall hjemreiser innenfor ordinær kvote må fylles ut"
        }
        brukerfeilHvis(fakta.begrunnelseAntallHjemreiser.isNullOrBlank()) {
            "Begrunnelse for antall hjemreiser må fylles ut"
        }
    }
}

/**
 * En reise som hører til et [VilkårMidlertidigBosted]. [egenVurdering] er resultatet av reisens egne delvilkår.
 * [paraplyvilkåretsResultat] er en kopi av resultatet til paraplyvilkåret, ikke reisens eget resultat.
 * [VilkårMidlertidigBosted] sjekker at kopien er oppdatert.
 */
data class VilkårReise(
    override val id: VilkårId = VilkårId.random(),
    override val globalId: VilkårGlobalId? = VilkårGlobalId.random(),
    val reiseId: ReiseId,
    override val fom: LocalDate,
    override val tom: LocalDate,
    val egenVurdering: Vilkårsresultat,
    val paraplyvilkåretsResultat: Vilkårsresultat,
    override val status: VilkårStatus?,
    override val delvilkårsett: List<Delvilkår>,
    val fakta: FaktaReiseROAH,
    override val slettetKommentar: String? = null,
) : VilkårROAH,
    Mergeable<LocalDate, VilkårReise> {
    /** En reise er bare oppfylt når paraplyvilkåret er oppfylt, uansett egen vurdering. En slettet reise forblir slettet. */
    override val resultat: Vilkårsresultat
        get() = if (erSlettet || paraplyvilkåretsResultat == Vilkårsresultat.OPPFYLT) egenVurdering else Vilkårsresultat.IKKE_OPPFYLT

    init {
        validatePeriode()
        brukerfeilHvisIkke(harGyldigTom()) {
            "Tom kan ikke settes til noe annet enn lik fom for ${fakta.typeReiseformål}"
        }
        feilHvis(harNegativUtgift()) {
            "Reisen har negativ utgift til offentlig transport"
        }
    }

    /** Oppstart og avslutning er én dag. Hjemreise kan vare over flere dager. */
    fun harGyldigTom(): Boolean = fakta.typeReiseformål == TypeReiseformål.HJEMREISE || fom == tom

    fun harNegativUtgift(): Boolean {
        val fakta = fakta as? FaktaOffentligTransport ?: return false
        return fakta.utgifterOffentligTransport < BigDecimal.ZERO
    }

    /**
     * En annen reise, som ikke er slettet og overlapper i tid. Reiser med samme formål og nøyaktig lik periode
     * kan overlappe.
     */
    fun overlapperMed(annen: VilkårReise): Boolean =
        annen.id != id && !annen.erSlettet && overlapper(annen) && !harSammeFormålOgPeriode(annen)

    /** [andreReiser] er alle reisene i behandlingen, og kan inneholde denne reisen og slettede reiser. */
    fun valider(
        aktivitet: VilkårperiodeAktivitet?,
        andreReiser: List<VilkårReise>,
    ) {
        VilkårAktivitetValidering.validerAktivitetOppfyltHeleVilkåret(aktivitet = aktivitet, vilkårsperiode = this)
        brukerfeilHvis(andreReiser.any { overlapperMed(it) }) {
            "Reisen overlapper i tid med en annen reise. Ta kontakt med utviklerteamet hvis du mener det burde vært mulig."
        }
    }

    private fun harSammeFormålOgPeriode(annen: VilkårReise) =
        fakta.typeReiseformål == annen.fakta.typeReiseformål && fom == annen.fom && tom == annen.tom

    override fun merge(other: VilkårReise): VilkårReise = this.copy(fom = minOf(this.fom, other.fom), tom = maxOf(this.tom, other.tom))
}
