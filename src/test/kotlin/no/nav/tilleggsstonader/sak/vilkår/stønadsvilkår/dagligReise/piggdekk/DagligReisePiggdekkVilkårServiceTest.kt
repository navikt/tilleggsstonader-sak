package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.faktaOffentligTransport
import no.nav.tilleggsstonader.sak.util.faktaPrivatBil
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.DagligReiseVilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.VilkårDagligReiseMapper.mapTilVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.LagreVilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.SvarOgBegrunnelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class DagligReisePiggdekkVilkårServiceTest {
    private val vilkårRepository = mockk<VilkårRepository>()
    private val behandlingService = mockk<BehandlingService>()
    private val vilkårService = mockk<VilkårService>()
    private val vilkårperiodeService = mockk<VilkårperiodeService>()
    private val unleashService = mockk<UnleashService> { every { isEnabled(Toggle.KAN_BEHANDLE_PIGGDEKK) } returns true }
    private val aktivitet =
        VilkårperiodeTestUtil.aktivitet(
            fom = 1 januar 2025,
            tom = 31 januar 2025,
            resultat = ResultatVilkårperiode.OPPFYLT,
        )

    private val privatBilGlobalId = VilkårGlobalId.random()

    private val service =
        DagligReisePiggdekkVilkårService(
            vilkårRepository = vilkårRepository,
            behandlingService = behandlingService,
            vilkårService = vilkårService,
            vilkårperiodeService = vilkårperiodeService,
            dagligReiseVilkårService =
                DagligReiseVilkårService(
                    vilkårRepository = vilkårRepository,
                    behandlingService = behandlingService,
                    vilkårService = vilkårService,
                    vilkårperiodeService = vilkårperiodeService,
                ),
            unleashService = unleashService,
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
                ),
            privatBilVilkårGlobalId = privatBilGlobalId,
        )

    private val behandling =
        saksbehandling(
            steg = StegType.VILKÅR,
            fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO),
        )

    private fun mockBehandlingOgVilkår(vararg vilkår: Vilkår) {
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns vilkår.toList()
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, behandling.id) } returns aktivitet.copy(behandlingId = behandling.id)
    }

    @Test
    fun `skal feile når piggdekk ikke er aktivert`() {
        mockBehandlingOgVilkår(privatBilVilkår())
        every { unleashService.isEnabled(Toggle.KAN_BEHANDLE_PIGGDEKK) } returns false

        assertThatExceptionOfType(Feil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Behandling av piggdekkavgift er ikke aktivert")
    }

    @Test
    fun `skal feile når privat bil-vilkåret ikke finnes`() {
        mockBehandlingOgVilkår()

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Fant ikke reisen med privat bil som piggdekkavgiften skal knyttes til")
    }

    @Test
    fun `skal feile når privat bil-vilkåret er slettet`() {
        mockBehandlingOgVilkår(privatBilVilkår().copy(status = VilkårStatus.SLETTET, slettetKommentar = "Slettet"))

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Fant ikke reisen med privat bil som piggdekkavgiften skal knyttes til")
    }

    @Test
    fun `skal feile når parent-vilkåret ikke gjelder privat bil`() {
        val offentligTransport =
            vilkårDagligReise(
                behandlingId = behandling.id,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                fakta = faktaOffentligTransport(periode = Datoperiode(1 januar 2025, 31 januar 2025)),
            ).copy(globalId = privatBilGlobalId).mapTilVilkår()
        mockBehandlingOgVilkår(offentligTransport)

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Piggdekkavgift kan bare knyttes til en reise med privat bil")
    }

    @Test
    fun `skal opprette piggdekkvilkår når perioden er innenfor privat bil-vilkåret`() {
        mockBehandlingOgVilkår(privatBilVilkår())
        every { vilkårRepository.insert(any<Vilkår>()) } answers { firstArg() }

        val vilkårMedLikeGrenser = lagreVilkår.copy(fom = aktivitet.fom, tom = aktivitet.tom)
        val resultat = service.opprettNyttVilkår(vilkårMedLikeGrenser, behandling.id)

        assertThat(resultat.fom).isEqualTo(aktivitet.fom)
        assertThat(resultat.tom).isEqualTo(aktivitet.tom)
        assertThat(resultat.privatBilVilkårGlobalId).isEqualTo(privatBilGlobalId)
        assertThat(resultat.fakta?.typeOblat).isEqualTo(TypeOblat.SESONGOBLAT)
        assertThat(resultat.fakta?.beløp).isEqualByComparingTo(BigDecimal("900"))
        verify(exactly = 1) { vilkårRepository.insert(match<Vilkår> { it.parentVilkår == privatBilGlobalId }) }
    }

    @Test
    fun `skal feile når piggdekkperiode ligger utenfor privat bil-vilkåret`() {
        mockBehandlingOgVilkår(privatBilVilkår())

        val utenforPeriode = lagreVilkår.copy(fom = 1 januar 2026, tom = 31 januar 2026)

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(utenforPeriode, behandling.id) }
            .withMessage("Perioden for piggdekkavgift må være innenfor perioden til reisen med privat bil")
    }

    @Test
    fun `skal ikke godta et annet privat bil-vilkår som dekker perioden`() {
        val annenReise = privatBilVilkår(globalId = VilkårGlobalId.random())
        val valgtReise = privatBilVilkår(fom = 1 januar 2025, tom = 5 januar 2025)
        mockBehandlingOgVilkår(annenReise, valgtReise)

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Perioden for piggdekkavgift må være innenfor perioden til reisen med privat bil")
    }

    @Test
    fun `skal validere aktiviteten til privat bil-vilkåret`() {
        mockBehandlingOgVilkår(privatBilVilkår())
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, behandling.id) } returns null
        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Aktiviteten finnes ikke")

        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, behandling.id) } returns
            aktivitet.copy(behandlingId = behandling.id, resultat = ResultatVilkårperiode.IKKE_OPPFYLT)
        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Aktiviteten er ikke oppfylt")
    }

    @Test
    fun `skal opprette piggdekkvilkår med nei-svar uten fakta`() {
        mockBehandlingOgVilkår(privatBilVilkår())
        every { vilkårRepository.insert(any<Vilkår>()) } answers { firstArg() }

        val neiVilkår =
            lagreVilkår.copy(
                svar =
                    mapOf(
                        RegelId.HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT to
                            SvarOgBegrunnelse(svar = SvarId.NEI, begrunnelse = "Ikke nødvendig utgift"),
                    ),
                fakta = null,
            )

        val resultat = service.opprettNyttVilkår(neiVilkår, behandling.id)

        assertThat(resultat.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(resultat.fakta).isNull()
        assertThat(resultat.privatBilVilkårGlobalId).isEqualTo(privatBilGlobalId)
    }

    @Test
    fun `skal feile når ja-svar mangler fakta`() {
        mockBehandlingOgVilkår(privatBilVilkår())

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår.copy(fakta = null), behandling.id) }
            .withMessage(
                "Type oblat, beløp og vurdering må fylles ut når bruker har nødvendige utgifter til piggdekkavgift",
            )
    }

    @Test
    fun `skal feile når nei-svar har fakta`() {
        mockBehandlingOgVilkår(privatBilVilkår())
        val neiMedFakta =
            lagreVilkår.copy(
                svar =
                    mapOf(
                        RegelId.HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT to
                            SvarOgBegrunnelse(svar = SvarId.NEI, begrunnelse = "Ikke nødvendig utgift"),
                    ),
            )

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(neiMedFakta, behandling.id) }
            .withMessage("Fakta for piggdekkavgift skal ikke fylles ut når bruker ikke har nødvendige utgifter")
    }

    private fun privatBilVilkår(
        fom: LocalDate = aktivitet.fom,
        tom: LocalDate = aktivitet.tom,
        globalId: VilkårGlobalId = privatBilGlobalId,
    ) = vilkårDagligReise(
        behandlingId = behandling.id,
        fom = fom,
        tom = tom,
        fakta =
            faktaPrivatBil(
                reiseperioder = listOf(faktaPrivatBil().faktaDelperioder.first().copy(fom = fom, tom = tom)),
            ).copy(aktivitetId = aktivitet.globalId),
    ).copy(globalId = globalId).mapTilVilkår()
}
