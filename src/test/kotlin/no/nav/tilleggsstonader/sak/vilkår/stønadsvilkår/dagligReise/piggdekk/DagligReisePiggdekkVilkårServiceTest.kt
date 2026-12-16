package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.faktaPrivatBil
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.VilkårDagligReiseMapper.mapTilVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.LagreVilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.SvarOgBegrunnelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class DagligReisePiggdekkVilkårServiceTest {
    private val vilkårRepository = mockk<VilkårRepository>()
    private val behandlingService = mockk<BehandlingService>()
    private val vilkårService = mockk<VilkårService>()

    private val service =
        DagligReisePiggdekkVilkårService(
            vilkårRepository = vilkårRepository,
            behandlingService = behandlingService,
            vilkårService = vilkårService,
        )

    private val lagreVilkår =
        LagreVilkårDagligReisePiggdekk(
            fom = 10 januar 2025,
            tom = 20 januar 2025,
            svar =
                mapOf(
                    RegelId.HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT to
                        SvarOgBegrunnelse(
                            svar = SvarId.JA,
                            begrunnelse = "Nødvendig for å kunne møte på tiltak",
                        ),
                ),
            fakta =
                FaktaDagligReisePiggdekk(
                    vurderingBilligsteOblat = "Sesongoblat er billigst",
                    typeOblat = TypeOblat.SESONGOBLAT,
                    beløp = BigDecimal("900"),
                    begrunnelse = "Nødvendig utgift knyttet til vinterkjøring",
                ),
        )

    @Test
    fun `skal feile når ingen aktive privatbil-vilkår finnes`() {
        val behandling =
            saksbehandling(
                steg = StegType.VILKÅR,
                fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO),
            )
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns emptyList()

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy {
                service.opprettNyttVilkår(
                    nyttVilkår = lagreVilkår,
                    behandlingId = behandling.id,
                )
            }.withMessage("Det finnes ingen aktive privatbil-vilkår å knytte piggdekkavgiften til")
    }

    @Test
    fun `skal opprette piggdekkvilkår når perioden er innenfor privatbil-vilkår`() {
        val behandling =
            saksbehandling(
                steg = StegType.VILKÅR,
                fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO),
            )
        val privatBilVilkår =
            vilkårDagligReise(
                behandlingId = behandling.id,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                fakta = faktaPrivatBil(),
            ).mapTilVilkår()

        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns listOf(privatBilVilkår)
        every { vilkårRepository.insert(any<Vilkår>()) } answers { firstArg() }

        val resultat = service.opprettNyttVilkår(lagreVilkår, behandling.id)

        assertThat(resultat.fom).isEqualTo(lagreVilkår.fom)
        assertThat(resultat.tom).isEqualTo(lagreVilkår.tom)
        assertThat(resultat.fakta.typeOblat).isEqualTo(TypeOblat.SESONGOBLAT)
        assertThat(resultat.fakta.beløp).isEqualByComparingTo(BigDecimal("900"))
        verify(exactly = 1) { vilkårRepository.insert(any<Vilkår>()) }
    }

    @Test
    fun `skal feile når piggdekkperiode ligger utenfor privatbil-vilkår`() {
        val behandlingId = BehandlingId.random()
        val behandling =
            saksbehandling(
                id = behandlingId,
                steg = StegType.VILKÅR,
                fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO),
            )
        val privatBilVilkår =
            vilkårDagligReise(
                behandlingId = behandlingId,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                fakta = faktaPrivatBil(),
            ).mapTilVilkår()

        every { behandlingService.hentSaksbehandling(behandlingId) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandlingId) } returns listOf(privatBilVilkår)

        val utenforPeriode = lagreVilkår.copy(fom = 1 januar 2026, tom = 31 januar 2026)

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy {
                service.opprettNyttVilkår(
                    nyttVilkår = utenforPeriode,
                    behandlingId = behandlingId,
                )
            }.withMessage("Periode for piggdekkavgift må være innenfor en privatbil-reiseperiode")
    }

    @Test
    fun `skal opprette piggdekkvilkår med nei-svar uten oblatfelter`() {
        val behandling =
            saksbehandling(
                steg = StegType.VILKÅR,
                fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO),
            )
        val privatBilVilkår =
            vilkårDagligReise(
                behandlingId = behandling.id,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                fakta = faktaPrivatBil(),
            ).mapTilVilkår()

        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns listOf(privatBilVilkår)
        every { vilkårRepository.insert(any<Vilkår>()) } answers { firstArg() }

        val neiVilkår =
            lagreVilkår.copy(
                svar =
                    mapOf(
                        RegelId.HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT to
                            SvarOgBegrunnelse(
                                svar = SvarId.NEI,
                                begrunnelse = "Ikke nødvendig utgift",
                            ),
                    ),
                fakta =
                    FaktaDagligReisePiggdekk(
                        vurderingBilligsteOblat = "",
                        typeOblat = null,
                        beløp = null,
                        begrunnelse = "Ikke nødvendig utgift",
                    ),
            )

        val resultat = service.opprettNyttVilkår(neiVilkår, behandling.id)

        assertThat(resultat.fakta.typeOblat).isNull()
        assertThat(resultat.fakta.beløp).isNull()
    }
}
