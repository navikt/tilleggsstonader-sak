package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.faktaPrivatBil
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.VilkårDagligReiseMapper.mapTilVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.LagreVilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDelperiodePrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.SvarOgBegrunnelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.Test
import java.util.Optional

class DagligReiseVilkårServiceTest {
    val vilkårRepository = mockk<VilkårRepository>()
    val vilkårService = mockk<VilkårService>()
    val behandlingService = mockk<BehandlingService>()
    val unleashService = mockk<UnleashService>()
    val vilkårperiodeService = mockk<VilkårperiodeService>(relaxed = true)

    val dagligReiseVilkårService =
        DagligReiseVilkårService(
            vilkårRepository = vilkårRepository,
            behandlingService = behandlingService,
            vilkårService = vilkårService,
            vilkårperiodeService = vilkårperiodeService,
        )

    val svarOffentligTransport =
        mapOf(
            RegelId.AVSTAND_OVER_SEKS_KM to SvarOgBegrunnelse(svar = SvarId.JA, begrunnelse = "begrunnelse"),
            RegelId.KAN_REISE_MED_OFFENTLIG_TRANSPORT to
                SvarOgBegrunnelse(
                    svar = SvarId.JA,
                    begrunnelse = "begrunnelse",
                ),
        )

    val nyttVilkår =
        LagreVilkårDagligReise(
            fom = 1 januar 2025,
            tom = 31 januar 2025,
            svar = svarOffentligTransport,
            fakta = faktaOffentligTransport(),
        )

    @Test
    fun `skal ikke kunne opprette vilkår når behandlingen er låst for redigering`() {
        val behandling = saksbehandling(status = BehandlingStatus.FERDIGSTILT)
        every { behandlingService.hentSaksbehandling(any<BehandlingId>()) } returns behandling

        assertThatExceptionOfType(Feil::class.java)
            .isThrownBy {
                dagligReiseVilkårService.opprettNyttVilkår(
                    nyttVilkår = nyttVilkår,
                    behandlingId = BehandlingId.random(),
                )
            }.withMessage("Kan ikke gjøre endringer på denne behandlingen fordi den er ferdigstilt.")
    }

    @Test
    fun `skal ikke kunne endre vilkår når behandlingen er låst for redigering`() {
        val behandling = saksbehandling(status = BehandlingStatus.FERDIGSTILT)
        every { behandlingService.hentSaksbehandling(any<BehandlingId>()) } returns behandling

        assertThatExceptionOfType(Feil::class.java)
            .isThrownBy {
                dagligReiseVilkårService.oppdaterVilkår(
                    nyttVilkår = nyttVilkår,
                    behandlingId = BehandlingId.random(),
                    vilkårId = VilkårId.random(),
                )
            }.withMessage("Kan ikke gjøre endringer på denne behandlingen fordi den er ferdigstilt.")
    }

    @Test
    fun `skal ikke kunne opprette vilkår når behandlingen ikke er i vilkårsteget`() {
        val behandling = saksbehandling(steg = StegType.INNGANGSVILKÅR)
        every { behandlingService.hentSaksbehandling(any<BehandlingId>()) } returns behandling

        assertThatExceptionOfType(Feil::class.java)
            .isThrownBy {
                dagligReiseVilkårService.opprettNyttVilkår(
                    nyttVilkår = nyttVilkår,
                    behandlingId = BehandlingId.random(),
                )
            }.withMessage("Kan ikke oppdatere vilkår når behandling er på steg=INNGANGSVILKÅR.")
    }

    @Test
    fun `skal validere aktivitet for offentlig transport ved opprettelse`() {
        val behandling =
            saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSR))
        every { behandlingService.hentSaksbehandling(any<BehandlingId>()) } returns behandling
        every { unleashService.isEnabled(any()) } returns true
        every { vilkårRepository.insert(any<Vilkår>()) } answers { firstArg() }

        val vilkår =
            nyttVilkår.copy(
                fakta =
                    FaktaOffentligTransport(
                        reiseId = dummyReiseId,
                        adresse = "Tiltaksveien 1",
                        reisedagerPerUke = 5,
                        prisEnkelbillett = 40,
                        prisSyvdagersbillett = null,
                        prisTrettidagersbillett = 800,
                        tiltaksvariant = TypeAktivitet.GRUPPEAMO,
                    ),
            )

        dagligReiseVilkårService.opprettNyttVilkår(
            nyttVilkår = vilkår,
            behandlingId = behandling.id,
        )

        verify {
            vilkårperiodeService.validerAktivitetMedTiltaksvariantInnenforPeriode(
                tiltaksvariant = TypeAktivitet.GRUPPEAMO,
                periode = Datoperiode(fom = 1 januar 2025, tom = 31 januar 2025),
                behandlingId = behandling.id,
            )
        }
    }

    @Test
    fun `skal ikke kunne endre vilkår når behandlingen ikke er i vilkårsteget`() {
        val behandling = saksbehandling(steg = StegType.INNGANGSVILKÅR)
        every { behandlingService.hentSaksbehandling(any<BehandlingId>()) } returns behandling

        assertThatExceptionOfType(Feil::class.java)
            .isThrownBy {
                dagligReiseVilkårService.oppdaterVilkår(
                    nyttVilkår = nyttVilkår,
                    behandlingId = BehandlingId.random(),
                    vilkårId = VilkårId.random(),
                )
            }.withMessage("Kan ikke oppdatere vilkår når behandling er på steg=INNGANGSVILKÅR.")
    }

    @Test
    fun `skal ikke kunne endre type på uendret vilkår fra forrige behandling`() {
        val behandling =
            saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        val vilkårId = VilkårId.random()
        val eksisterendeVilkår =
            vilkårDagligReise(
                behandlingId = behandling.id,
                status = VilkårStatus.UENDRET,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                fakta =
                    faktaPrivatBil(
                        reiseperioder =
                            listOf(
                                FaktaDelperiodePrivatBil(
                                    fom = 1 januar 2025,
                                    tom = 31 januar 2025,
                                    reisedagerPerUke = 5,
                                    bompengerPerDag = null,
                                    fergekostnadPerDag = null,
                                    skalBehandlesManuelt = false,
                                    begrunnelseManuellBehandling = "",
                                ),
                            ),
                    ),
            ).copy(id = vilkårId)

        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { unleashService.isEnabled(any()) } returns true
        every { vilkårRepository.findById(vilkårId) } returns Optional.of(eksisterendeVilkår.mapTilVilkår())
        every { vilkårRepository.findByBehandlingId(any()) } returns emptyList()

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy {
                dagligReiseVilkårService.oppdaterVilkår(
                    nyttVilkår = nyttVilkår,
                    behandlingId = behandling.id,
                    vilkårId = vilkårId,
                )
            }.withMessage(
                "Du kan ikke endre type på en eksisterende reise fra forrige behandling. For å endre type må du slette reisen og opprette en ny reise.",
            )
    }

    @Test
    fun `skal ikke kunne endre type på endret vilkår fra forrige behandling`() {
        val behandling =
            saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        val vilkårId = VilkårId.random()
        val eksisterendeVilkår =
            vilkårDagligReise(
                behandlingId = behandling.id,
                status = VilkårStatus.ENDRET,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                fakta =
                    faktaPrivatBil(
                        reiseperioder =
                            listOf(
                                FaktaDelperiodePrivatBil(
                                    fom = 1 januar 2025,
                                    tom = 31 januar 2025,
                                    reisedagerPerUke = 5,
                                    bompengerPerDag = null,
                                    fergekostnadPerDag = null,
                                    skalBehandlesManuelt = false,
                                    begrunnelseManuellBehandling = "",
                                ),
                            ),
                    ),
            ).copy(id = vilkårId)

        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { unleashService.isEnabled(any()) } returns true
        every { vilkårRepository.findById(vilkårId) } returns Optional.of(eksisterendeVilkår.mapTilVilkår())
        every { vilkårRepository.findByBehandlingId(any()) } returns emptyList()

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy {
                dagligReiseVilkårService.oppdaterVilkår(
                    nyttVilkår = nyttVilkår,
                    behandlingId = behandling.id,
                    vilkårId = vilkårId,
                )
            }.withMessage(
                "Du kan ikke endre type på en eksisterende reise fra forrige behandling. For å endre type må du slette reisen og opprette en ny reise.",
            )
    }

    @Test
    fun `skal kunne endre type på nytt vilkår`() {
        val behandling =
            saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        val vilkårId = VilkårId.random()
        val eksisterendeVilkår =
            vilkårDagligReise(
                behandlingId = behandling.id,
                status = VilkårStatus.NY,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                fakta =
                    faktaPrivatBil(
                        reiseperioder =
                            listOf(
                                FaktaDelperiodePrivatBil(
                                    fom = 1 januar 2025,
                                    tom = 31 januar 2025,
                                    reisedagerPerUke = 5,
                                    bompengerPerDag = null,
                                    fergekostnadPerDag = null,
                                    skalBehandlesManuelt = false,
                                    begrunnelseManuellBehandling = "",
                                ),
                            ),
                    ),
            ).copy(id = vilkårId)

        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { unleashService.isEnabled(any()) } returns true
        every { vilkårRepository.findById(vilkårId) } returns Optional.of(eksisterendeVilkår.mapTilVilkår())
        every { vilkårRepository.findByBehandlingId(any()) } returns emptyList()
        every { vilkårRepository.update(any<Vilkår>()) } answers { firstArg() }

        dagligReiseVilkårService.oppdaterVilkår(
            nyttVilkår = nyttVilkår,
            behandlingId = behandling.id,
            vilkårId = vilkårId,
        )

        verify(exactly = 1) { vilkårRepository.update(any<Vilkår>()) }
    }

    fun faktaOffentligTransport(
        reiseId: ReiseId = dummyReiseId,
        adresse: String? = "Tiltaksveien 1",
        reisedagerPerUke: Int = 5,
        prisEnkelbillett: Int? = 40,
        prisSyvdagersbillett: Int? = null,
        prisTrettidagersbillett: Int? = 800,
    ) = FaktaOffentligTransport(
        reiseId = reiseId,
        adresse = adresse,
        reisedagerPerUke = reisedagerPerUke,
        prisEnkelbillett = prisEnkelbillett,
        prisSyvdagersbillett = prisSyvdagersbillett,
        prisTrettidagersbillett = prisTrettidagersbillett,
    )

    @Test
    fun `skal beholde globalId ved oppdatering`() {
        val behandling = saksbehandling(steg = StegType.VILKÅR)
        val globalId = VilkårGlobalId.random()
        val eksisterende =
            vilkårDagligReise(behandlingId = behandling.id)
                .mapTilVilkår()
                .copy(globalId = globalId)
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findById(eksisterende.id) } returns Optional.of(eksisterende)
        every { vilkårRepository.findByBehandlingId(any()) } returns emptyList()
        every { vilkårRepository.update(any<Vilkår>()) } answers { firstArg() }

        dagligReiseVilkårService.oppdaterVilkår(nyttVilkår, behandling.id, eksisterende.id)

        verify(exactly = 1) {
            vilkårRepository.update(match<Vilkår> { it.globalId == globalId })
        }
    }
}
