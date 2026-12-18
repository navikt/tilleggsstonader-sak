package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvisIkke
import no.nav.tilleggsstonader.libs.feil.feilHvisIkke
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.SlettetVilkårResultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårAktivitetValidering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.VilkårDagligReisePiggdekkMapper.mapTilVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.VilkårDagligReisePiggdekkMapper.mapTilVilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.LagreVilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.VilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReisePrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SlettVilkårRequest
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.evalutation.RegelEvaluering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggVilkårFraSvar
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.DagligReisePiggdekkRegel
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DagligReisePiggdekkVilkårService(
    private val vilkårRepository: VilkårRepository,
    private val behandlingService: BehandlingService,
    private val vilkårService: VilkårService,
    private val vilkårperiodeService: VilkårperiodeService,
) {
    fun hentVilkårForBehandling(behandlingId: BehandlingId): List<VilkårDagligReisePiggdekk> =
        vilkårRepository
            .findByBehandlingId(behandlingId)
            .filter { it.type == VilkårType.DAGLIG_REISE_PIGGDEKK }
            .map { it.mapTilVilkårDagligReisePiggdekk() }
            .sortedBy { it.fom }

    @Transactional
    fun opprettNyttVilkår(
        nyttVilkår: LagreVilkårDagligReisePiggdekk,
        behandlingId: BehandlingId,
    ): VilkårDagligReisePiggdekk {
        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        validerBehandling(behandling)
        validerFaktaMotSvar(nyttVilkår)
        validerPeriodeInnenforPrivatBilVilkår(nyttVilkår, behandlingId)
        validerAktivitet(nyttVilkår, behandlingId)

        val vilkår = lagVilkårMedVurderingerOgResultat(behandlingId, nyttVilkår)
        val lagretVilkår = vilkårRepository.insert(vilkår.mapTilVilkår())

        return lagretVilkår.mapTilVilkårDagligReisePiggdekk()
    }

    @Transactional
    fun oppdaterVilkår(
        nyttVilkår: LagreVilkårDagligReisePiggdekk,
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
    ): VilkårDagligReisePiggdekk {
        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        validerBehandling(behandling)
        validerFaktaMotSvar(nyttVilkår)
        validerPeriodeInnenforPrivatBilVilkår(nyttVilkår, behandlingId)
        validerAktivitet(nyttVilkår, behandlingId)

        val eksisterendeVilkår =
            vilkårRepository
                .findByIdOrThrow(vilkårId)
                .also {
                    brukerfeilHvisIkke(it.behandlingId == behandlingId && it.type == VilkårType.DAGLIG_REISE_PIGGDEKK) {
                        "Fant ikke piggdekkvilkåret i behandlingen"
                    }
                }.mapTilVilkårDagligReisePiggdekk()

        val vilkår = lagVilkårMedVurderingerOgResultat(behandlingId, nyttVilkår, eksisterendeVilkår)
        val lagretVilkår = vilkårRepository.update(vilkår.mapTilVilkår())

        return lagretVilkår.mapTilVilkårDagligReisePiggdekk()
    }

    @Transactional
    fun slettVilkår(
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
        slettetKommentar: String?,
    ): SlettetVilkårResultat =
        vilkårService.slettVilkår(
            SlettVilkårRequest(
                id = vilkårId,
                behandlingId = behandlingId,
                kommentar = slettetKommentar,
            ),
        )

    private fun lagVilkårMedVurderingerOgResultat(
        behandlingId: BehandlingId,
        nyttVilkår: LagreVilkårDagligReisePiggdekk,
        eksisterendeVilkår: VilkårDagligReisePiggdekk? = null,
    ): VilkårDagligReisePiggdekk {
        val delvilkårsett =
            ByggVilkårFraSvar.byggDelvilkårsettFraSvarOgVilkårsregel(
                vilkårsregel = DagligReisePiggdekkRegel(),
                svar = nyttVilkår.svar,
            )

        return VilkårDagligReisePiggdekk(
            behandlingId = behandlingId,
            id = eksisterendeVilkår?.id ?: VilkårId.random(),
            globalId = eksisterendeVilkår?.globalId ?: VilkårGlobalId.random(),
            fom = nyttVilkår.fom,
            tom = nyttVilkår.tom,
            status = utledStatus(eksisterendeVilkår),
            delvilkårsett = delvilkårsett,
            resultat = RegelEvaluering.utledVilkårResultat(delvilkårsett),
            fakta = nyttVilkår.fakta,
        )
    }

    private fun utledStatus(eksisterendeVilkår: VilkårDagligReisePiggdekk?): VilkårStatus? =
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

    private fun validerPeriodeInnenforPrivatBilVilkår(
        nyttVilkår: LagreVilkårDagligReisePiggdekk,
        behandlingId: BehandlingId,
    ) {
        val privatBilVilkår =
            vilkårRepository
                .findByBehandlingId(behandlingId)
                .filter { it.type == VilkårType.DAGLIG_REISE && it.status != VilkårStatus.SLETTET }
                .filter { it.fakta is FaktaDagligReisePrivatBil }

        brukerfeilHvisIkke(privatBilVilkår.isNotEmpty()) {
            "Det finnes ingen aktive privatbil-vilkår å knytte piggdekkavgiften til"
        }

        val aktivitetId = nyttVilkår.fakta?.aktivitetId
        brukerfeilHvisIkke(
            privatBilVilkår.any {
                val fom = requireNotNull(it.fom) { "Forventer fom på daglig reise-vilkår ${it.id}" }
                val tom = requireNotNull(it.tom) { "Forventer tom på daglig reise-vilkår ${it.id}" }
                val gjelderAktivitet =
                    aktivitetId == null || (it.fakta as? FaktaDagligReisePrivatBil)?.aktivitetId == aktivitetId
                gjelderAktivitet && nyttVilkår.fom >= fom && nyttVilkår.tom <= tom
            },
        ) {
            if (aktivitetId == null) {
                "Perioden for piggdekkavgift må være innenfor en privatbilperiode"
            } else {
                "Perioden for piggdekkavgift må være innenfor en privatbilperiode for den valgte aktiviteten"
            }
        }
    }

    private fun validerAktivitet(
        nyttVilkår: LagreVilkårDagligReisePiggdekk,
        behandlingId: BehandlingId,
    ) {
        val fakta = nyttVilkår.fakta ?: return
        val aktivitet = vilkårperiodeService.hentAktivitet(fakta.aktivitetId, behandlingId)
        VilkårAktivitetValidering.validerAktivitetOppfyltHeleVilkåret(aktivitet, nyttVilkår)
    }

    private fun validerFaktaMotSvar(nyttVilkår: LagreVilkårDagligReisePiggdekk) {
        val svar =
            nyttVilkår
                .svar[RegelId.HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT]
                ?.svar

        if (svar == SvarId.JA) {
            val fakta = nyttVilkår.fakta
            brukerfeilHvis(fakta == null) {
                "Aktivitet, type oblat, beløp og vurdering må fylles ut når bruker har nødvendige utgifter til piggdekkavgift"
            }
            brukerfeilHvisIkke(fakta.vurderingBilligsteOblat.isNotBlank()) {
                "Vurdering av billigste oblatalternativ må settes når bruker har nødvendige utgifter til piggdekkavgift"
            }
        } else {
            brukerfeilHvis(nyttVilkår.fakta != null) {
                "Fakta for piggdekkavgift skal ikke fylles ut når bruker ikke har nødvendige utgifter"
            }
        }
    }
}
