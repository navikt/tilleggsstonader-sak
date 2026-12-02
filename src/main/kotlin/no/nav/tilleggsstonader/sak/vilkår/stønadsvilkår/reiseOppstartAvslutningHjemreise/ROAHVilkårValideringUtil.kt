package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårAktivitetValidering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAHReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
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
     * Paraplyvilkår valideres i tillegg av [VilkårMidlertidigBosted.valider].
     * [aktivitet] er aktiviteten vilkåret refererer til. [eksisterendeVilkår] er null når vilkåret opprettes.
     * [vilkårIBehandling] er alle vilkår i behandlingen, siden globalId ikke er unik på tvers av behandlinger.
     */
    fun validerVilkår(
        nyttVilkår: LagreVilkårROAH,
        aktivitet: VilkårperiodeAktivitet?,
        eksisterendeVilkår: Vilkår?,
        vilkårIBehandling: List<Vilkår>,
    ) {
        if (nyttVilkår is LagreVilkårROAHReise) {
            VilkårAktivitetValidering.validerAktivitetOppfyltHeleVilkåret(aktivitet, nyttVilkår)
            validerReiseMotParaply(nyttVilkår, eksisterendeVilkår, vilkårIBehandling)
        }
        if (eksisterendeVilkår != null) {
            validerKanOppdatereVilkår(eksisterendeVilkår, nyttVilkår)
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

    /** Reisene som refererer til paraplyvilkåret, inkludert slettede. */
    internal fun finnReiserUnderParaply(
        paraply: VilkårMidlertidigBosted,
        vilkårIBehandling: List<Vilkår>,
    ): List<VilkårReise> {
        val paraplyGlobalId = paraply.globalId ?: return emptyList()
        return vilkårIBehandling
            .filter { it.parentVilkår == paraplyGlobalId }
            .map { it.mapTilVilkårROAH() }
            .filterIsInstance<VilkårReise>()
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
     * Endepunktet kan bare slette ROAH-vilkår. Paraplyvilkår valideres i tillegg av
     * [VilkårMidlertidigBosted.validerKanSlettes].
     */
    internal fun validerKanSlettes(
        vilkår: Vilkår,
        vilkårIBehandling: List<Vilkår>,
    ) {
        validerErROAHVilkår(vilkår)
        val paraply = vilkår.mapTilVilkårROAH() as? VilkårMidlertidigBosted ?: return
        paraply.validerKanSlettes(finnReiserUnderParaply(paraply, vilkårIBehandling))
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

        val paraply =
            parentVilkår.mapTilVilkårROAH() as? VilkårMidlertidigBosted
                ?: error("Forventer at paraplyvilkåret er et VilkårMidlertidigBosted")
        paraply.validerReise(reise = nyttVilkår, reiseAktivitetId = nyttVilkår.aktivitetId)
    }
}
