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
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SlettVilkårRequest
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.evalutation.RegelEvaluering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.hentVilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggVilkårFraSvar
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.ROAH_VILKÅRSTYPER
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.finnParaplyvilkårFor
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.tilParaplyvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.AktivitetMedParaplyvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAHReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagretVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.SlettetVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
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

    fun hentOppfylteParaplyvilkår(behandlingId: BehandlingId): List<VilkårMidlertidigBosted> =
        hentParaplyvilkår(behandlingId).filter { it.resultat == Vilkårsresultat.OPPFYLT }

    private fun hentParaplyvilkårMedId(
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
    ): VilkårMidlertidigBosted = hentParaplyvilkår(behandlingId).single { it.id == vilkårId }

    fun hentVilkårGruppertPåAktivitet(behandlingId: BehandlingId): List<AktivitetMedParaplyvilkår> {
        val aktiviteter = vilkårperiodeService.hentVilkårperioder(behandlingId).aktiviteter
        val paraplyvilkårPerAktivitet = hentParaplyvilkår(behandlingId).groupBy { it.aktivitetId }

        return aktiviteter
            .sortedBy { it.fom }
            .map { AktivitetMedParaplyvilkår(aktivitet = it, paraplyvilkår = paraplyvilkårPerAktivitet[it.globalId].orEmpty()) }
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
        validerErROAHVilkår(hentVilkårForBehandling(vilkårId = vilkårId, behandlingId = behandlingId))
        val paraply = hentParaplyvilkår(behandlingId).finnParaplyvilkårFor(vilkårId)

        return if (paraply.id == vilkårId) {
            slettParaplyvilkår(paraply = paraply, slettetKommentar = slettetKommentar)
        } else {
            slettReise(paraply = paraply, reiseId = vilkårId, slettetKommentar = slettetKommentar)
        }
    }

    private fun slettParaplyvilkår(
        paraply: VilkårMidlertidigBosted,
        slettetKommentar: String?,
    ): SlettetVilkårROAH {
        paraply.validerKanSlettes()
        val resultat =
            slett(vilkårId = paraply.id, behandlingId = paraply.behandlingId, slettetKommentar = slettetKommentar)
        // TODO: Egen oppgave i favro
        // Et paraplyvilkår som er slettet permanent, finnes ikke lenger og kan ikke leses på nytt. Frontend trenger
        // likevel vilkåret i svaret, så da svarer vi med paraplyvilkåret slik det var før slettingen.
        val slettetParaply =
            if (resultat.slettetPermanent) {
                paraply
            } else {
                hentParaplyvilkårMedId(behandlingId = paraply.behandlingId, vilkårId = paraply.id)
            }
        return SlettetVilkårROAH(
            slettetPermanent = resultat.slettetPermanent,
            vilkår = LagretVilkårROAH(paraply = slettetParaply, vilkår = slettetParaply),
        )
    }

    private fun slettReise(
        paraply: VilkårMidlertidigBosted,
        reiseId: VilkårId,
        slettetKommentar: String?,
    ): SlettetVilkårROAH {
        val resultat =
            slett(vilkårId = reiseId, behandlingId = paraply.behandlingId, slettetKommentar = slettetKommentar)
        // TODO: Egen oppgave i favro
        // En reise som er slettet permanent, finnes ikke lenger og kan ikke leses på nytt. Frontend trenger likevel
        // reisen i svaret, så da svarer vi med paraplyvilkåret og reisen slik de var før slettingen.
        val paraplyEtterSletting =
            if (resultat.slettetPermanent) {
                paraply
            } else {
                hentParaplyvilkårMedId(behandlingId = paraply.behandlingId, vilkårId = paraply.id)
            }
        return SlettetVilkårROAH(
            slettetPermanent = resultat.slettetPermanent,
            vilkår =
                LagretVilkårROAH(
                    paraply = paraplyEtterSletting,
                    vilkår = paraplyEtterSletting.reiser.single { it.id == reiseId },
                ),
        )
    }

    private fun slett(
        vilkårId: VilkårId,
        behandlingId: BehandlingId,
        slettetKommentar: String?,
    ) = vilkårService.slettVilkår(
        SlettVilkårRequest(id = vilkårId, behandlingId = behandlingId, kommentar = slettetKommentar),
    )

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

    private fun lagreReise(
        nyttVilkår: LagreVilkårROAHReise,
        behandlingId: BehandlingId,
        eksisterendeVilkår: Vilkår?,
    ): LagretVilkårROAH {
        val paraplyvilkår = hentParaplyvilkår(behandlingId)
        val delvilkårsett = byggDelvilkårsett(nyttVilkår = nyttVilkår)
        val eksisterendeParaply =
            paraplyvilkår.singleOrNull { it.globalId == nyttVilkår.parentVilkår }
                ?: feil("Paraplyvilkåret finnes ikke i behandlingen")
        val reise =
            VilkårReise(
                id = eksisterendeVilkår?.id ?: VilkårId.random(),
                globalId = eksisterendeVilkår?.globalId ?: VilkårGlobalId.random(),
                fom = nyttVilkår.fom,
                tom = nyttVilkår.tom,
                reiseId = nyttVilkår.reiseId,
                status = utledStatus(eksisterendeVilkår),
                delvilkårsett = delvilkårsett,
                egenVurdering = RegelEvaluering.utledVilkårResultat(delvilkårsett),
                paraplyvilkåretsResultat = eksisterendeParaply.resultat,
                fakta = nyttVilkår.fakta,
            )
        val paraply = eksisterendeParaply.medReise(reise)
        reise.valider(
            aktivitet = vilkårperiodeService.hentAktivitet(paraply.aktivitetId, behandlingId),
            andreReiser = paraplyvilkår.flatMap { it.reiser },
        )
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
            ).medReiserFra(eksisterendeParaply)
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
