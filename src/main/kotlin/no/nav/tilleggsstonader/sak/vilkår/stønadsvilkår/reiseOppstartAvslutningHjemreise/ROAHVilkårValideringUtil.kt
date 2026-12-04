package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvisIkke
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårAktivitetValidering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAHReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeAktivitet

/** Validering av vilkår for reise oppstart, avslutning og hjemreise (ROAH). Uten oppslag, slik at den kan enhetstestes. */
object ROAHVilkårValideringUtil {
    private val ROAH_VILKÅRSTYPER =
        setOf(
            VilkårType.ROAH_OPPSTART_AVSLUTNING,
            VilkårType.ROAH_HJEMREISE,
            VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
        )

    /**
     * Validerer et vilkår som skal lagres. Kalles fra servicen etter at den har hentet det som trengs.
     * [aktivitet] er aktiviteten vilkåret refererer til. [eksisterendeVilkår] er null når vilkåret opprettes.
     * [vilkårIBehandling] er alle vilkår i behandlingen, siden globalId ikke er unik på tvers av behandlinger.
     */
    fun validerVilkår(
        nyttVilkår: LagreVilkårROAH,
        aktivitet: VilkårperiodeAktivitet?,
        eksisterendeVilkår: Vilkår?,
        vilkårIBehandling: List<Vilkår>,
    ) {
        VilkårAktivitetValidering.validerAktivitetOppfyltHeleVilkåret(aktivitet, nyttVilkår)
        validerIkkeOverlappendeParaplyvilkår(nyttVilkår, eksisterendeVilkår, vilkårIBehandling)
        if (nyttVilkår is LagreVilkårROAHReise) {
            validerReiseMotParaply(nyttVilkår, eksisterendeVilkår, vilkårIBehandling)
            validerIkkeOverlappendeReiser(nyttVilkår, eksisterendeVilkår, vilkårIBehandling)
        }
        if (eksisterendeVilkår != null) {
            validerKanOppdatereVilkår(eksisterendeVilkår, nyttVilkår)
            validerReiserMotEndretParaply(
                nyttVilkår,
                finnReiserUnderParaply(eksisterendeVilkår, vilkårIBehandling),
            )
        }
    }

    /** Paraplyvilkår på samme aktivitet kan ikke overlappe hverandre. Slettede paraplyvilkår ignoreres. */
    internal fun validerIkkeOverlappendeParaplyvilkår(
        nyttVilkår: LagreVilkårROAH,
        eksisterendeVilkår: Vilkår?,
        vilkårIBehandling: List<Vilkår>,
    ) {
        if (nyttVilkår !is LagreVilkårMidlertidigBosted) return
        val overlapper =
            vilkårIBehandling
                .filter { it.type == VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE }
                .filter { it.id != eksisterendeVilkår?.id && it.status != VilkårStatus.SLETTET }
                .map { it.mapTilVilkårROAH() }
                .any { it.aktivitetId == nyttVilkår.aktivitetId && it.overlapper(nyttVilkår) }
        brukerfeilHvis(overlapper) {
            "Perioden hvor bruker bor borte overlapper med en annen periode hvor bruker bor borte på samme aktivitet"
        }
    }

    /**
     * Reiser i behandlingen kan ikke overlappe i tid. Unntaket er reiser med samme formål og nøyaktig lik fom og tom.
     * Slettede reiser og reisen som oppdateres ignoreres.
     */
    internal fun validerIkkeOverlappendeReiser(
        nyReise: LagreVilkårROAHReise,
        eksisterendeVilkår: Vilkår?,
        vilkårIBehandling: List<Vilkår>,
    ) {
        val overlapper =
            vilkårIBehandling
                .filter { it.type == VilkårType.ROAH_OPPSTART_AVSLUTNING || it.type == VilkårType.ROAH_HJEMREISE }
                .filter { it.id != eksisterendeVilkår?.id && it.status != VilkårStatus.SLETTET }
                .map { it.mapTilVilkårROAH() }
                .filterIsInstance<VilkårReise>()
                .any { it.overlapper(nyReise) && !it.erLikReise(nyReise) }
        brukerfeilHvis(overlapper) {
            "Reisen overlapper i tid med en annen reise. Ta kontakt med utviklerteamet hvis du mener det burde vært mulig."
        }
    }

    private fun VilkårReise.erLikReise(nyReise: LagreVilkårROAHReise) =
        fakta.typeReiseformål == nyReise.fakta.typeReiseformål && fom == nyReise.fom && tom == nyReise.tom

    private fun validerReiseMotParaply(
        nyttVilkår: LagreVilkårROAHReise,
        eksisterendeVilkår: Vilkår?,
        vilkårIBehandling: List<Vilkår>,
    ) {
        val parentGlobalId = nyttVilkår.parentVilkår
        val parentVilkår = vilkårIBehandling.singleOrNull { it.globalId == parentGlobalId }
        validerTilhørendeParaplyvilkår(nyttVilkår, parentVilkår, eksisterendeVilkår?.id)
    }

    private fun finnReiserUnderParaply(
        paraply: Vilkår,
        vilkårIBehandling: List<Vilkår>,
    ): List<Vilkår> {
        val paraplyGlobalId = paraply.globalId ?: return emptyList()
        return vilkårIBehandling.filter { it.parentVilkår == paraplyGlobalId && it.status != VilkårStatus.SLETTET }
    }

    private fun validerErROAHVilkår(vilkår: Vilkår) {
        feilHvis(vilkår.type !in ROAH_VILKÅRSTYPER) {
            "Vilkåret er ikke et vilkår for reise oppstart, avslutning og hjemreise"
        }
    }

    /**
     * Endepunktet kan bare oppdatere vilkår for reise oppstart, avslutning og hjemreise, ikke andre vilkårstyper.
     * En reise kan heller ikke bli et paraplyvilkår, eller omvendt, ved oppdatering.
     */
    internal fun validerKanOppdatereVilkår(
        eksisterendeVilkår: Vilkår,
        nyttVilkår: LagreVilkårROAH,
    ) {
        validerErROAHVilkår(eksisterendeVilkår)
        val erEksisterendeVilkårParaplyvilkår = eksisterendeVilkår.type == VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE
        val erNyttVilkårParaplyvilkår = nyttVilkår is LagreVilkårMidlertidigBosted
        feilHvis(erEksisterendeVilkårParaplyvilkår != erNyttVilkårParaplyvilkår) {
            "Kan ikke endre mellom reise og paraplyvilkår"
        }
    }

    /**
     * Endepunktet kan bare slette ROAH-vilkår, og et paraplyvilkår kan ikke slettes så lenge det finnes
     * reiser (som ikke er slettet) som hører til det.
     */
    internal fun validerKanSlettes(
        vilkår: Vilkår,
        vilkårIBehandling: List<Vilkår>,
    ) {
        validerErROAHVilkår(vilkår)
        if (vilkår.type != VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE) return
        brukerfeilHvis(finnReiserUnderParaply(vilkår, vilkårIBehandling).isNotEmpty()) {
            "Perioden hvor bruker bor borte har reiser knyttet til seg og kan ikke slettes. Slett reisene først."
        }
    }

    /**
     * Paraplyens nye periode må fortsatt inneholde alle reisene som hører til den,
     * og paraplyen kan ikke flyttes til en annen aktivitet enn reisene har.
     * [reiser] er reisene som refererer til paraplyen, uten slettede.
     */
    internal fun validerReiserMotEndretParaply(
        nyttVilkår: LagreVilkårROAH,
        reiser: List<Vilkår>,
    ) {
        if (nyttVilkår !is LagreVilkårMidlertidigBosted) return
        val reiserROAH = reiser.map { it.mapTilVilkårROAH() }
        brukerfeilHvis(reiserROAH.any { it.aktivitetId != nyttVilkår.aktivitetId }) {
            "Aktiviteten kan ikke endres fordi det finnes reiser som hører til perioden hvor bruker bor borte. " +
                "Endre eller slett reisene først."
        }
        val antallUtenfor = reiserROAH.count { !nyttVilkår.inneholder(it) }
        brukerfeilHvis(antallUtenfor > 0) {
            "Perioden hvor bruker bor borte kan ikke endres fordi $antallUtenfor reise(r) ville havnet utenfor. " +
                "Endre eller slett reisen først."
        }
    }

    /** Antall hjemreiser innenfor ordinær kvote og begrunnelsen må være vurdert når paraplyvilkåret er oppfylt. */
    internal fun validerAntallHjemreiser(
        fakta: FaktaMidlertidigBosted,
        resultat: Vilkårsresultat,
    ) {
        if (resultat != Vilkårsresultat.OPPFYLT) return
        brukerfeilHvis(fakta.antallHjemreiserOrdinærKvote == null) {
            "Antall hjemreiser innenfor ordinær kvote må fylles ut"
        }
        brukerfeilHvis(fakta.begrunnelseAntallHjemreiser.isNullOrBlank()) {
            "Begrunnelse for antall hjemreiser må fylles ut"
        }
    }

    /**
     * En reise kan høre til et paraplyvilkår (midlertidig bosted), referert med paraplyvilkårets globalId.
     * [parentVilkår] er paraplyvilkåret slått opp i samme behandling, eller null hvis det ikke finnes.
     * [vilkårId] er null når vilkåret opprettes. Feilmeldingene inneholder ingen verdier fra vilkåret.
     */
    internal fun validerTilhørendeParaplyvilkår(
        nyttVilkår: LagreVilkårROAHReise,
        parentVilkår: Vilkår?,
        vilkårId: VilkårId?,
    ) {
        feilHvis(parentVilkår == null) { "Paraplyvilkåret finnes ikke i behandlingen" }
        feilHvis(parentVilkår.id == vilkårId) { "Et vilkår kan ikke referere til seg selv" }
        feilHvis(parentVilkår.status == VilkårStatus.SLETTET) { "Paraplyvilkåret er slettet" }
        feilHvis(parentVilkår.type != VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE) {
            "Referansen peker ikke på et paraplyvilkår"
        }

        val paraply = parentVilkår.mapTilVilkårROAH()
        feilHvis(paraply.aktivitetId != nyttVilkår.aktivitetId) {
            "Reisen må høre til samme aktivitet som paraplyvilkåret"
        }
        brukerfeilHvisIkke(paraply.inneholder(nyttVilkår)) {
            "Reisens periode må være innenfor perioden hvor bruker bor borte"
        }
    }
}
