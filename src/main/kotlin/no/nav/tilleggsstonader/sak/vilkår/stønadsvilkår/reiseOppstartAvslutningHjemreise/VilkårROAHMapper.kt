package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.util.Applikasjonsversjon
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.DelvilkårWrapper
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ROAHReiseVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaReiseROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise

object VilkårROAHMapper {
    val ROAH_VILKÅRSTYPER =
        setOf(
            VilkårType.ROAH_OPPSTART_AVSLUTNING,
            VilkårType.ROAH_HJEMREISE,
            VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
        )

    /**
     * Bygger paraplyvilkårene i en behandling med reisene som hører til dem. Vilkår av andre typer ignoreres.
     * [this] skal være vilkårene med lagret resultat, siden resultatet til reisene utledes av [VilkårMidlertidigBosted].
     */
    fun List<Vilkår>.tilParaplyvilkår(): List<VilkårMidlertidigBosted> {
        val (paraplyer, reiser) =
            filter { it.type in ROAH_VILKÅRSTYPER }
                .partition { it.type == VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE }
        val paraplyIder = paraplyer.mapNotNull { it.globalId }.toSet()
        // En slettet reise kan peke på et paraplyvilkår som er slettet permanent. Den hører ikke lenger til noe.
        val (reiserMedParaply, reiserUtenParaply) = reiser.partition { it.parentVilkår in paraplyIder }
        feilHvis(reiserUtenParaply.any { it.status != VilkårStatus.SLETTET }) {
            "Fant reiser som ikke hører til et paraplyvilkår i behandlingen"
        }
        val reiserPerParaply = reiserMedParaply.groupBy { it.parentVilkår }

        val paraplyvilkår =
            paraplyer.map { paraply ->
                paraply.mapTilMidlertidigBosted(reiser = reiserPerParaply[paraply.globalId].orEmpty().map { it.mapTilReise() })
            }
        return paraplyvilkår.sortedBy { it.fom }
    }

    /** Paraplyvilkåret som er vilkåret selv, eller som reisen hører til. */
    fun List<VilkårMidlertidigBosted>.finnParaplyvilkårFor(vilkårId: VilkårId): VilkårMidlertidigBosted =
        single { it.id == vilkårId || it.reiser.any { reise -> reise.id == vilkårId } }

    fun Vilkår.mapTilReise(): VilkårReise {
        val fakta = this.fakta as? ROAHReiseVilkårFakta ?: feil("Vilkår $id er ikke et reisevilkår")
        return VilkårReise(
            id = id,
            globalId = globalId,
            fom = this.fom ?: error("Forventer at fom er satt"),
            tom = this.tom ?: error("Forventer at tom er satt"),
            reiseId = fakta.reiseId,
            resultat = this.resultat,
            status = this.status,
            delvilkårsett = this.delvilkårsett,
            fakta = fakta.mapTilFaktaReiseROAH(),
        )
    }

    fun Vilkår.mapTilMidlertidigBosted(reiser: List<VilkårReise>): VilkårMidlertidigBosted {
        val fakta = this.fakta as? FaktaROAHMidlertidigBosted ?: feil("Vilkår $id er ikke et paraplyvilkår")
        return VilkårMidlertidigBosted(
            id = id,
            globalId = globalId ?: feil("Paraplyvilkår $id mangler globalId"),
            behandlingId = behandlingId,
            fom = this.fom ?: error("Forventer at fom er satt"),
            tom = this.tom ?: error("Forventer at tom er satt"),
            aktivitetId = fakta.aktivitetId,
            resultat = this.resultat,
            status = this.status,
            delvilkårsett = this.delvilkårsett,
            fakta = fakta.mapTilFaktaMidlertidigBosted(),
            reiser = reiser.sortedBy { it.fom },
        )
    }

    /** Lagrer bare paraplyvilkåret, ikke reisene. */
    fun VilkårMidlertidigBosted.mapTilVilkår() =
        tilVilkår(
            behandlingId = this.behandlingId,
            type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
            fakta = this.fakta.mapTilVilkårFakta(aktivitetId = this.aktivitetId),
            parentVilkår = null,
        )

    /** Behandling, aktivitet og referansen til paraplyvilkåret hentes fra [paraply]. */
    fun VilkårReise.mapTilVilkår(paraply: VilkårMidlertidigBosted) =
        tilVilkår(
            behandlingId = paraply.behandlingId,
            type = this.fakta.vilkårType,
            fakta = this.fakta.mapTilVilkårFakta(reiseId = this.reiseId, aktivitetId = paraply.aktivitetId),
            parentVilkår = paraply.globalId,
        )

    private fun VilkårROAH.tilVilkår(
        behandlingId: BehandlingId,
        type: VilkårType,
        fakta: VilkårFakta,
        parentVilkår: VilkårGlobalId?,
    ) = Vilkår(
        id = this.id,
        globalId = this.globalId,
        behandlingId = behandlingId,
        resultat = this.resultat,
        status = this.status,
        type = type,
        fom = this.fom,
        tom = this.tom,
        erFremtidigUtgift = false,
        delvilkårwrapper = DelvilkårWrapper(this.delvilkårsett),
        opphavsvilkår = null,
        gitVersjon = Applikasjonsversjon.versjon,
        fakta = fakta,
        parentVilkår = parentVilkår,
    )

    private fun ROAHReiseVilkårFakta.mapTilFaktaReiseROAH(): FaktaReiseROAH =
        when (this) {
            is FaktaROAHOffentligTransport -> this.mapTilFakta()
            is FaktaROAHPrivatBil -> this.mapTilFakta()
            is FaktaROAHUbestemt -> this.mapTilFakta()
        }

    private fun FaktaROAHOffentligTransport.mapTilFakta() =
        FaktaOffentligTransport(
            typeReiseformål = this.typeReiseformål,
            nødvendigUtgift = this.nødvendigUtgift,
            utgifterOffentligTransport = this.utgifterOffentligTransport,
            begrunnelse = this.begrunnelse,
        )

    private fun FaktaROAHPrivatBil.mapTilFakta() =
        FaktaPrivatBil(
            typeReiseformål = this.typeReiseformål,
            nødvendigUtgift = this.nødvendigUtgift,
            reiseavstand = this.reiseavstand,
            bompenger = this.bompenger,
            fergekostnad = this.fergekostnad,
            parkering = this.parkering,
            piggdekkavgift = this.piggdekkavgift,
            begrunnelse = this.begrunnelse,
        )

    private fun FaktaROAHMidlertidigBosted.mapTilFaktaMidlertidigBosted() =
        FaktaMidlertidigBosted(
            fraAdresse = this.fraAdresse,
            tilAdresse = this.tilAdresse,
            antallHjemreiserOrdinærKvote = this.antallHjemreiserOrdinærKvote,
            begrunnelseAntallHjemreiser = this.begrunnelseAntallHjemreiser,
        )

    private fun FaktaROAHUbestemt.mapTilFakta() = FaktaUbestemtType(typeReiseformål = this.typeReiseformål)
}
