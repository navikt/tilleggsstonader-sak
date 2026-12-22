package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.feil.brukerfeil
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.util.Applikasjonsversjon
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Delvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.DelvilkårWrapper
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseArbeidVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SluttSvarRegel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.hentVilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggVilkårFraSvar.byggDelvilkårsettFraSvarOgVilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.domain.ReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.domain.ReiseArbeidVurdering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.domain.SlettetReiseArbeidVilkår
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ReiseArbeidVilkårService(
    private val vilkårRepository: VilkårRepository,
    private val vilkårService: VilkårService,
    private val behandlingService: BehandlingService,
    private val unleashService: UnleashService,
) {
    fun hent(behandlingId: BehandlingId): List<ReiseArbeidVilkår> {
        validerBehandling(behandlingId = behandlingId, skalEndres = false)
        return vilkårRepository
            .findByBehandlingId(behandlingId = behandlingId)
            .filter { it.type == VilkårType.REISE_ARBEID }
            .map { it.tilReiseArbeidVilkår() }
            .sortedBy { it.reisedato }
    }

    @Transactional
    fun lagre(
        behandlingId: BehandlingId,
        vilkårId: VilkårId?,
        vurdering: ReiseArbeidVurdering,
    ): ReiseArbeidVilkår {
        validerBehandling(behandlingId = behandlingId, skalEndres = true)
        val rad = vilkårId?.let { hentAktivRad(behandlingId = behandlingId, vilkårId = it) }
        val delvilkår = vurderReiseArbeidVilkår(vurdering = vurdering)
        if (rad == null) {
            val nyttVilkår =
                ReiseArbeidVilkår(
                    id = VilkårId.random(),
                    reisedato = vurdering.reisedato,
                    resultat = delvilkår.resultat,
                    status = VilkårStatus.NY,
                    delvilkårsett = listOf(delvilkår),
                    fakta = vurdering.fakta,
                    kanSlettesPermanent = true,
                )
            return vilkårRepository.insert(nyttVilkår.tilNyRad(behandlingId = behandlingId)).tilReiseArbeidVilkår()
        }
        val eksisterende = rad.tilReiseArbeidVilkår()
        val oppdatert =
            eksisterende.copy(
                reisedato = vurdering.reisedato,
                resultat = delvilkår.resultat,
                delvilkårsett = listOf(delvilkår),
                fakta = vurdering.fakta,
                status = if (eksisterende.status == VilkårStatus.UENDRET) VilkårStatus.ENDRET else eksisterende.status,
            )
        return vilkårRepository.update(rad.medOppdatertReise(vilkår = oppdatert)).tilReiseArbeidVilkår()
    }

    @Transactional
    fun slett(
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
        kommentar: String?,
    ): SlettetReiseArbeidVilkår {
        validerBehandling(behandlingId = behandlingId, skalEndres = true)
        val vilkår = hentAktivRad(behandlingId = behandlingId, vilkårId = vilkårId).tilReiseArbeidVilkår()
        brukerfeilHvis(!vilkår.kanSlettesPermanent && kommentar.isNullOrBlank()) {
            "Begrunn hvorfor reisen skal slettes"
        }
        brukerfeilHvis(vilkår.kanSlettesPermanent && !kommentar.isNullOrBlank()) {
            "Du skal ikke oppgi en begrunnelse når reisen slettes permanent"
        }
        val resultat = vilkårService.slettVilkår(behandlingId = behandlingId, vilkårId = vilkårId, kommentar = kommentar)
        return SlettetReiseArbeidVilkår(slettetPermanent = resultat.slettetPermanent, vilkår = resultat.vilkår.tilReiseArbeidVilkår())
    }

    private fun hentAktivRad(
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
    ): Vilkår =
        vilkårRepository
            .findById(vilkårId)
            .orElse(null)
            ?.takeIf { it.behandlingId == behandlingId && it.type == VilkårType.REISE_ARBEID && it.status != VilkårStatus.SLETTET }
            ?: brukerfeil("Fant ikke et aktivt reisevilkår i behandlingen")

    private fun validerBehandling(
        behandlingId: BehandlingId,
        skalEndres: Boolean,
    ) {
        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        brukerfeilHvis(behandling.stønadstype != Stønadstype.REISE_ARBEID) { "Behandlingen gjelder ikke reise til arbeid" }
        if (skalEndres) {
            brukerfeilHvis(
                !unleashService.isEnabled(Toggle.KAN_BEHANDLE_REISE_ARBEID),
            ) { "Behandling av reise til arbeid er ikke aktivert" }
            brukerfeilHvis(behandling.steg != StegType.VILKÅR) { "Reisevilkår kan bare endres på vilkårssteget" }
            behandling.status.validerKanBehandlingRedigeres()
        }
    }
}

private fun ReiseArbeidVilkår.tilNyRad(behandlingId: BehandlingId): Vilkår =
    Vilkår(
        id = id,
        globalId = VilkårGlobalId.random(),
        behandlingId = behandlingId,
        status = status,
        type = VilkårType.REISE_ARBEID,
        fom = reisedato,
        tom = reisedato,
        resultat = resultat,
        erFremtidigUtgift = false,
        delvilkårwrapper = DelvilkårWrapper(delvilkårsett),
        opphavsvilkår = null,
        gitVersjon = Applikasjonsversjon.versjon,
        parentVilkår = null,
        fakta = fakta,
    )

private fun Vilkår.medOppdatertReise(vilkår: ReiseArbeidVilkår): Vilkår =
    copy(
        fom = vilkår.reisedato,
        tom = vilkår.reisedato,
        resultat = vilkår.resultat,
        status = vilkår.status,
        delvilkårwrapper = DelvilkårWrapper(vilkår.delvilkårsett),
        fakta = vilkår.fakta,
    )

private fun Vilkår.tilReiseArbeidVilkår(): ReiseArbeidVilkår =
    ReiseArbeidVilkår(
        id = id,
        reisedato = requireNotNull(fom) { "Reisevilkår mangler reisedato" },
        resultat = resultat,
        status = requireNotNull(status) { "Reisevilkår mangler status" },
        delvilkårsett = delvilkårsett,
        fakta = requireNotNull(fakta as? ReiseArbeidVilkårFakta) { "Reisevilkår mangler reisefakta" },
        kanSlettesPermanent = kanSlettesPemanent(),
        slettetKommentar = slettetKommentar,
    )

internal fun vurderReiseArbeidVilkår(vurdering: ReiseArbeidVurdering): Delvilkår {
    val reiseArbeidRegel = hentVilkårsregel(vilkårType = VilkårType.REISE_ARBEID)
    val delvilkår =
        try {
            byggDelvilkårsettFraSvarOgVilkårsregel(vilkårsregel = reiseArbeidRegel, svar = vurdering.svar).single()
        } catch (_: Feil) {
            brukerfeil("Kontroller svarene og fyll ut påkrevde begrunnelser")
        }
    val siste = delvilkår.vurderinger.last()
    val svar = siste.svar ?: brukerfeil("Du må svare på alle spørsmålene i vurderingen")
    val slutt =
        reiseArbeidRegel.regel(siste.regelId).svarMapping[svar] as? SluttSvarRegel
            ?: brukerfeil("Du må svare på alle spørsmålene i vurderingen")
    val forventetFaktatype = slutt.tilhørendeFaktaType ?: TypeVilkårFakta.REISE_ARBEID_UBESTEMT
    brukerfeilHvis(forventetFaktatype != vurdering.fakta.faktatype()) { "Reisefakta må samsvare med valgt transportmåte" }
    vurdering.fakta.valider()
    return delvilkår
}
