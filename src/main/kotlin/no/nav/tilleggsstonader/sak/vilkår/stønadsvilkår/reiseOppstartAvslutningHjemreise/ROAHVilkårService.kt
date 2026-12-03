package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.libs.feil.feilHvisIkke
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SlettVilkårRequest
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.evalutation.RegelEvaluering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.hentVilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggVilkårFraSvar
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.ROAH_VILKÅRSTYPER
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.finnParaplyvilkårFor
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.tilParaplyvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.AktivitetMedReiser
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAHReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagretVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.SlettetVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ROAHVilkårService(
    private val vilkårRepository: VilkårRepository,
    private val behandlingService: BehandlingService,
    private val vilkårService: VilkårService,
    private val vilkårperiodeService: VilkårperiodeService,
    private val unleashService: UnleashService,
) {
    /** Paraplyvilkårene i behandlingen med reisene sine. Leser lagret resultat, siden domenet utleder resultatet til reisene. */
    fun hentParaplyvilkår(behandlingId: BehandlingId): List<VilkårMidlertidigBosted> =
        vilkårRepository.findByBehandlingId(behandlingId).tilParaplyvilkår()

    fun hentVilkårGruppertPåAktivitet(behandlingId: BehandlingId): List<AktivitetMedReiser> {
        val aktiviteter = vilkårperiodeService.hentVilkårperioder(behandlingId).aktiviteter
        val paraplyvilkårPerAktivitet = hentParaplyvilkår(behandlingId).groupBy { it.aktivitetId }

        return aktiviteter
            .sortedBy { it.fom }
            .map { aktivitet ->
                AktivitetMedReiser(
                    aktivitetId = aktivitet.globalId,
                    aktivitetType = aktivitet.type as AktivitetType,
                    tiltaksvariant = aktivitet.tiltaksvariant,
                    fom = aktivitet.fom,
                    tom = aktivitet.tom,
                    paraplyvilkår = paraplyvilkårPerAktivitet[aktivitet.globalId].orEmpty(),
                )
            }
    }

    @Transactional
    fun opprettNyttVilkår(
        nyttVilkår: LagreVilkårROAH,
        behandlingId: BehandlingId,
    ): LagretVilkårROAH {
        validerKanEndreVilkår(behandlingId = behandlingId)

        return lagre(nyttVilkår = nyttVilkår, behandlingId = behandlingId, eksisterendeVilkår = null)
    }

    @Transactional
    fun oppdaterVilkår(
        nyttVilkår: LagreVilkårROAH,
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
    ): LagretVilkårROAH {
        validerKanEndreVilkår(behandlingId = behandlingId)
        val eksisterendeVilkår = hentVilkårForBehandling(vilkårId, behandlingId)
        validerKanOppdatereVilkår(eksisterendeVilkår, nyttVilkår)

        return lagre(nyttVilkår = nyttVilkår, behandlingId = behandlingId, eksisterendeVilkår = eksisterendeVilkår)
    }

    @Transactional
    fun slettVilkår(
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
        slettetKommentar: String?,
    ): SlettetVilkårROAH {
        val vilkår = hentVilkårForBehandling(vilkårId, behandlingId)
        val vilkårIBehandling = vilkårRepository.findByBehandlingId(vilkår.behandlingId)
        validerErROAHVilkår(vilkår)
        val paraply = vilkårIBehandling.tilParaplyvilkår().finnParaplyvilkårFor(vilkårId)
        if (paraply.id == vilkårId) {
            paraply.validerKanSlettes()
        }

        val resultat =
            vilkårService.slettVilkår(
                SlettVilkårRequest(
                    id = vilkårId,
                    behandlingId = behandlingId,
                    kommentar = slettetKommentar,
                ),
            )
        return SlettetVilkårROAH(
            slettetPermanent = resultat.slettetPermanent,
            vilkår = LagretVilkårROAH(paraply = paraply, vilkår = resultat.vilkår.tilVilkårROAH(paraply)),
        )
    }

    private fun lagre(
        nyttVilkår: LagreVilkårROAH,
        behandlingId: BehandlingId,
        eksisterendeVilkår: Vilkår?,
    ): LagretVilkårROAH =
        when (nyttVilkår) {
            is LagreVilkårROAHReise ->
                lagreReise(
                    nyttVilkår = nyttVilkår,
                    behandlingId = behandlingId,
                    eksisterendeVilkår = eksisterendeVilkår,
                )
            is LagreVilkårMidlertidigBosted ->
                lagreParaplyvilkår(
                    nyttVilkår = nyttVilkår,
                    behandlingId = behandlingId,
                    eksisterendeVilkår = eksisterendeVilkår,
                )
        }

    /** Bygger vilkåret, validerer det i paraplyvilkåret og lagrer bare vilkåret som er endret. */
    private fun lagreReise(
        nyttVilkår: LagreVilkårROAHReise,
        behandlingId: BehandlingId,
        eksisterendeVilkår: Vilkår?,
    ): LagretVilkårROAH {
        val paraplyvilkår = hentParaplyvilkår(behandlingId)
        val delvilkårsett = byggDelvilkårsett(nyttVilkår = nyttVilkår)
        val reise =
            VilkårReise(
                id = eksisterendeVilkår?.id ?: VilkårId.random(),
                globalId = eksisterendeVilkår?.globalId ?: VilkårGlobalId.random(),
                fom = nyttVilkår.fom,
                tom = nyttVilkår.tom,
                reiseId = nyttVilkår.reiseId,
                status = utledStatus(eksisterendeVilkår),
                delvilkårsett = delvilkårsett,
                resultat = RegelEvaluering.utledVilkårResultat(delvilkårsett),
                fakta = nyttVilkår.fakta,
            )
        val paraply =
            paraplyvilkår
                .singleOrNull { it.globalId == nyttVilkår.parentVilkår }
                ?.medReise(reise)
                ?: feil("Paraplyvilkåret finnes ikke i behandlingen")
        reise.valider(aktivitet = vilkårperiodeService.hentAktivitet(paraply.aktivitetId, behandlingId))
        lagreVilkår(vilkår = reise.mapTilVilkår(paraply), eksisterendeVilkår = eksisterendeVilkår)
        return LagretVilkårROAH(paraply = paraply, vilkår = reise)
    }

    private fun lagreParaplyvilkår(
        nyttVilkår: LagreVilkårMidlertidigBosted,
        behandlingId: BehandlingId,
        eksisterendeVilkår: Vilkår?,
    ): LagretVilkårROAH {
        val paraplyvilkår = hentParaplyvilkår(behandlingId)
        val delvilkårsett = byggDelvilkårsett(nyttVilkår = nyttVilkår)
        val eksisterendeParaply = eksisterendeVilkår?.let { paraplyvilkår.single { it.id == eksisterendeVilkår.id } }
        val paraply =
            VilkårMidlertidigBosted(
                behandlingId = behandlingId,
                id = eksisterendeVilkår?.id ?: VilkårId.random(),
                globalId = eksisterendeParaply?.globalId ?: VilkårGlobalId.random(),
                fom = nyttVilkår.fom,
                tom = nyttVilkår.tom,
                aktivitetId = nyttVilkår.aktivitetId,
                status = utledStatus(eksisterendeVilkår),
                delvilkårsett = delvilkårsett,
                resultat = RegelEvaluering.utledVilkårResultat(delvilkårsett),
                fakta = nyttVilkår.fakta,
                reiser = eksisterendeParaply?.reiser.orEmpty(),
            )
        paraply.valider(
            aktivitet = vilkårperiodeService.hentAktivitet(paraply.aktivitetId, behandlingId),
            paraplyvilkårIBehandlingen = paraplyvilkår,
            eksisterende = eksisterendeParaply,
        )
        lagreVilkår(vilkår = paraply.mapTilVilkår(), eksisterendeVilkår = eksisterendeVilkår)
        return LagretVilkårROAH(paraply = paraply, vilkår = paraply)
    }

    private fun byggDelvilkårsett(nyttVilkår: LagreVilkårROAH) =
        ByggVilkårFraSvar.byggDelvilkårsettFraSvarOgVilkårsregel(
            vilkårsregel = hentVilkårsregel(nyttVilkår.vilkårType),
            svar = nyttVilkår.svar,
        )

    private fun lagreVilkår(
        vilkår: Vilkår,
        eksisterendeVilkår: Vilkår?,
    ) {
        if (eksisterendeVilkår == null) {
            vilkårRepository.insert(vilkår)
        } else {
            vilkårRepository.update(vilkår)
        }
    }

    private fun Vilkår.tilVilkårROAH(paraply: VilkårMidlertidigBosted): VilkårROAH =
        if (type == VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE) mapTilMidlertidigBosted(paraply.reiser) else mapTilReise()

    private fun hentVilkårForBehandling(
        vilkårId: VilkårId,
        behandlingId: BehandlingId,
    ): Vilkår {
        val vilkår = vilkårRepository.findByIdOrThrow(vilkårId)
        feilHvis(vilkår.behandlingId != behandlingId) { "Vilkåret tilhører ikke behandlingen" }
        return vilkår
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
    private fun validerKanOppdatereVilkår(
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

    private fun utledStatus(eksisterendeVilkår: Vilkår?): VilkårStatus? =
        when {
            eksisterendeVilkår == null -> VilkårStatus.NY
            eksisterendeVilkår.status == VilkårStatus.UENDRET -> VilkårStatus.ENDRET
            else -> eksisterendeVilkår.status
        }

    private fun validerBehandling(behandling: Saksbehandling) {
        validerErIVilkårSteg(behandling)
        validerErRedigerbar(behandling)
    }

    private fun validerErIVilkårSteg(behandling: Saksbehandling) {
        feilHvisIkke(behandling.steg == StegType.VILKÅR) {
            "Kan ikke oppdatere vilkår når behandling er på steg=${behandling.steg}."
        }
    }

    private fun validerErRedigerbar(behandling: Saksbehandling) {
        behandling.status.validerKanBehandlingRedigeres()
    }

    private fun validerFeatureToggle() {
        val kanBehandleROAH =
            unleashService.isEnabled(Toggle.KAN_BEHANDLE_REISE_OPPSTART_AVSLUTNING_HJEMREISE)

        feilHvis(!kanBehandleROAH) {
            "TS-sak støtter foreløpig ikke behandling av saker som gjelder reise oppstart, avslutning eller hjemreise"
        }
    }

    private fun validerKanEndreVilkår(behandlingId: BehandlingId) {
        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        validerBehandling(behandling)
        validerFeatureToggle()
    }
}
