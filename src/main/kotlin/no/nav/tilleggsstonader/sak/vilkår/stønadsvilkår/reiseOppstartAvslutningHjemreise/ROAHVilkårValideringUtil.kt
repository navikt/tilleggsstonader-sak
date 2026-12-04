package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvisIkke
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårAktivitetValidering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAHReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeAktivitet

/** Validering av vilkår for reise oppstart, avslutning og hjemreise (ROAH). Uten oppslag, slik at den kan enhetstestes. */
object ROAHVilkårValideringUtil {
    private val REGLER_FOR_SÆRLIG_BEHOV =
        setOf(
            RegelId.ROAH_HJEMREISE_SÆRLIG_BEHOV_UTENFOR_KVOTE,
            RegelId.ROAH_HJEMREISE_SÆRLIG_BEHOV_INNENFOR_KVOTE,
        )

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

    /**
     * Oppfylte hjemreiser innenfor ordinær kvote kan ikke være flere enn antallet saksbehandler har satt på paraplyen.
     * [lagretVilkår] er vilkåret slik det blir lagret, med utledet resultat.
     * Uten antall på paraplyen er det ingen grense.
     */
    fun validerHjemreiserInnenforKvote(
        lagretVilkår: VilkårROAH,
        vilkårIBehandling: List<Vilkår>,
    ) {
        val paraply: VilkårMidlertidigBosted
        val reiser: List<VilkårReise>
        when (lagretVilkår) {
            is VilkårMidlertidigBosted -> {
                paraply = lagretVilkår
                reiser = finnHjemreiserUnderParaply(lagretVilkår.globalId, vilkårIBehandling)
            }

            is VilkårReise -> {
                if (lagretVilkår.fakta.typeReiseformål != TypeReiseformål.HJEMREISE) return
                paraply =
                    vilkårIBehandling
                        .singleOrNull { it.globalId == lagretVilkår.parentVilkår }
                        ?.mapTilVilkårROAH() as? VilkårMidlertidigBosted
                        ?: feil("Fant ikke paraplyvilkåret til hjemreisen")
                reiser =
                    finnHjemreiserUnderParaply(paraply.globalId, vilkårIBehandling)
                        .filter { it.id != lagretVilkår.id } + lagretVilkår
            }
        }
        val kvote = paraply.fakta.antallHjemreiserOrdinærKvote ?: return
        val antall = antallHjemreiserInnenforOrdinærKvote(reiser)
        brukerfeilHvis(antall > kvote) {
            when (lagretVilkår) {
                is VilkårReise ->
                    "Alle $kvote hjemreiser innenfor ordinær kvote er brukt. " +
                        "Hjemreisen kan bare godkjennes hvis bruker har et særlig behov."

                is VilkårMidlertidigBosted ->
                    "Det er godkjent $antall hjemreiser innenfor ordinær kvote. " +
                        "Antall hjemreiser kan ikke settes lavere enn det."
            }
        }
    }

    /**
     * Teller oppfylte hjemreiser som går av ordinær kvote. Hjemreiser med samme fom og tom regnes som én.
     * Har én av dem særlig behov, regnes hele gruppen som særlig behov og telles ikke.
     */
    internal fun antallHjemreiserInnenforOrdinærKvote(reiser: List<VilkårReise>): Int =
        reiser
            .filter { it.fakta.typeReiseformål == TypeReiseformål.HJEMREISE }
            .filter { it.resultat == Vilkårsresultat.OPPFYLT && it.status != VilkårStatus.SLETTET }
            .groupBy { it.fom to it.tom }
            .values
            .count { reiserISammePeriode -> reiserISammePeriode.none { it.erPgaSærligBehov() } }

    private fun VilkårReise.erPgaSærligBehov(): Boolean =
        delvilkårsett.any { delvilkår ->
            delvilkår.vurderinger.any { it.regelId in REGLER_FOR_SÆRLIG_BEHOV && it.svar == SvarId.JA }
        }

    private fun finnHjemreiserUnderParaply(
        paraplyGlobalId: VilkårGlobalId?,
        vilkårIBehandling: List<Vilkår>,
    ): List<VilkårReise> =
        vilkårIBehandling
            .filter { paraplyGlobalId != null && it.parentVilkår == paraplyGlobalId && it.status != VilkårStatus.SLETTET }
            .map { it.mapTilVilkårROAH() }
            .filterIsInstance<VilkårReise>()
}
