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
import java.time.LocalDate

/**
 * Et vilkår for reise oppstart, avslutning og hjemreise er enten en reise ([VilkårReise])
 * eller et paraplyvilkår for midlertidig bosted ([VilkårMidlertidigBosted]) som reiser kan høre til.
 */
sealed interface VilkårROAH : Periode<LocalDate> {
    val id: VilkårId
    val globalId: VilkårGlobalId?
    val behandlingId: BehandlingId
    val aktivitetId: VilkårperiodeGlobalId
    override val fom: LocalDate
    override val tom: LocalDate
    val resultat: Vilkårsresultat
    val status: VilkårStatus?
    val delvilkårsett: List<Delvilkår>
    val slettetKommentar: String?
}

/** Paraplyvilkåret for en periode hvor bruker bor midlertidig borte. Reiser kan referere til det med [globalId]. */
data class VilkårMidlertidigBosted(
    override val id: VilkårId = VilkårId.random(),
    override val globalId: VilkårGlobalId? = VilkårGlobalId.random(),
    override val behandlingId: BehandlingId,
    override val aktivitetId: VilkårperiodeGlobalId,
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val resultat: Vilkårsresultat,
    override val status: VilkårStatus?,
    override val delvilkårsett: List<Delvilkår>,
    val fakta: FaktaMidlertidigBosted,
    override val slettetKommentar: String? = null,
) : VilkårROAH {
    init {
        validatePeriode()
        validerAntallHjemreiser()
    }

    /**
     * Validerer paraplyvilkåret mot det rundt det ved opprettelse og oppdatering.
     * [andreParaplyvilkår] er paraplyvilkårene i behandlingen, og kan inneholde dette vilkåret og slettede vilkår.
     * [reiser] er reisene som refererer til paraplyvilkåret, og kan inneholde slettede reiser.
     */
    fun valider(
        aktivitet: VilkårperiodeAktivitet?,
        andreParaplyvilkår: List<VilkårMidlertidigBosted>,
        reiser: List<VilkårReise>,
    ) {
        VilkårAktivitetValidering.validerAktivitetOppfyltHeleVilkåret(aktivitet = aktivitet, vilkårsperiode = this)
        validerIkkeOverlappendeParaplyvilkår(andreParaplyvilkår)
        validerReiser(reiser)
    }

    /** Paraplyvilkåret kan ikke slettes så lenge det har reiser som ikke er slettet. */
    fun validerKanSlettes(reiser: List<VilkårReise>) {
        brukerfeilHvis(reiser.any { it.status != VilkårStatus.SLETTET }) {
            "Perioden hvor bruker bor borte har reiser knyttet til seg og kan ikke slettes. Slett reisene først."
        }
    }

    /**
     * En reise som skal høre til paraplyvilkåret, må ha samme aktivitet og ligge innenfor perioden.
     * Feil aktivitet er en intern feil, siden frontend bare tilbyr paraplyvilkår på reisens aktivitet.
     */
    fun validerReise(
        reise: Periode<LocalDate>,
        reiseAktivitetId: VilkårperiodeGlobalId,
    ) {
        feilHvis(reiseAktivitetId != aktivitetId) {
            "Reisen må høre til samme aktivitet som paraplyvilkåret"
        }
        brukerfeilHvisIkke(inneholder(reise)) {
            "Reisens periode må være innenfor perioden hvor bruker bor borte"
        }
    }

    /** Antall hjemreiser innenfor ordinær kvote og begrunnelsen må være vurdert når paraplyvilkåret er oppfylt. */
    private fun validerAntallHjemreiser() {
        if (resultat != Vilkårsresultat.OPPFYLT) return
        brukerfeilHvis(fakta.antallHjemreiserOrdinærKvote == null) {
            "Antall hjemreiser innenfor ordinær kvote må fylles ut"
        }
        brukerfeilHvis(fakta.begrunnelseAntallHjemreiser.isNullOrBlank()) {
            "Begrunnelse for antall hjemreiser må fylles ut"
        }
    }

    /** Paraplyvilkår på samme aktivitet kan ikke overlappe hverandre. Slettede paraplyvilkår ignoreres. */
    private fun validerIkkeOverlappendeParaplyvilkår(andreParaplyvilkår: List<VilkårMidlertidigBosted>) {
        val overlapper =
            andreParaplyvilkår
                .filter { it.id != id && it.status != VilkårStatus.SLETTET }
                .any { it.aktivitetId == aktivitetId && it.overlapper(this) }
        brukerfeilHvis(overlapper) {
            "Perioden hvor bruker bor borte overlapper med en annen periode hvor bruker bor borte på samme aktivitet"
        }
    }

    /**
     * Perioden må inneholde alle reisene som hører til paraplyvilkåret,
     * og paraplyvilkåret kan ikke ha en annen aktivitet enn reisene. Slettede reiser ignoreres.
     */
    private fun validerReiser(reiser: List<VilkårReise>) {
        val aktiveReiser = reiser.filter { it.status != VilkårStatus.SLETTET }
        brukerfeilHvis(aktiveReiser.any { it.aktivitetId != aktivitetId }) {
            "Aktiviteten kan ikke endres fordi det finnes reiser som hører til perioden hvor bruker bor borte. " +
                "Endre eller slett reisene først."
        }
        val antallUtenfor = aktiveReiser.count { !inneholder(it) }
        brukerfeilHvis(antallUtenfor > 0) {
            "Perioden hvor bruker bor borte kan ikke endres fordi $antallUtenfor reise(r) ville havnet utenfor. " +
                "Endre eller slett reisen først."
        }
    }
}

data class VilkårReise(
    override val id: VilkårId = VilkårId.random(),
    override val globalId: VilkårGlobalId? = VilkårGlobalId.random(),
    override val behandlingId: BehandlingId,
    override val aktivitetId: VilkårperiodeGlobalId,
    val reiseId: ReiseId,
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val resultat: Vilkårsresultat,
    override val status: VilkårStatus?,
    override val delvilkårsett: List<Delvilkår>,
    val fakta: FaktaReiseROAH,
    override val slettetKommentar: String? = null,
    val parentVilkår: VilkårGlobalId,
) : VilkårROAH,
    Mergeable<LocalDate, VilkårReise> {
    init {
        validatePeriode()
    }

    override fun merge(other: VilkårReise): VilkårReise = this.copy(fom = minOf(this.fom, other.fom), tom = maxOf(this.tom, other.tom))
}
