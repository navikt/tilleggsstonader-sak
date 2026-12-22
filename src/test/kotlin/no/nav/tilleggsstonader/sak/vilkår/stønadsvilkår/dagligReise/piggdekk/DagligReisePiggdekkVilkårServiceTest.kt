package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.util.dummyAktivitetId
import no.nav.tilleggsstonader.sak.util.fagsak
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
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Optional

class DagligReisePiggdekkVilkårServiceTest {
    private val vilkårRepository = mockk<VilkårRepository>()
    private val behandlingService = mockk<BehandlingService>()
    private val vilkårService = mockk<VilkårService>()
    private val vilkårperiodeService = mockk<VilkårperiodeService>()
    private val aktivitet =
        VilkårperiodeTestUtil.aktivitet(
            fom = 1 januar 2025,
            tom = 31 januar 2025,
            resultat = ResultatVilkårperiode.OPPFYLT,
        )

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
                    aktivitetId = aktivitet.globalId,
                    vurderingBilligsteOblat = "Sesongoblat er billigst",
                    typeOblat = TypeOblat.SESONGOBLAT,
                    beløp = BigDecimal("900"),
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
            privatBilVilkår(behandlingId = behandling.id, fom = 1 januar 2025, tom = 31 januar 2025, aktivitetId = aktivitet.globalId)

        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns listOf(privatBilVilkår)
        every { vilkårRepository.insert(any<Vilkår>()) } answers { firstArg() }
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, behandling.id) } returns aktivitet.copy(behandlingId = behandling.id)

        val vilkårMedLikeGrenser = lagreVilkår.copy(fom = aktivitet.fom, tom = aktivitet.tom)
        val resultat = service.opprettNyttVilkår(vilkårMedLikeGrenser, behandling.id)

        assertThat(resultat.fom).isEqualTo(aktivitet.fom)
        assertThat(resultat.tom).isEqualTo(aktivitet.tom)
        assertThat(resultat.fakta?.aktivitetId).isEqualTo(aktivitet.globalId)
        assertThat(resultat.fakta?.typeOblat).isEqualTo(TypeOblat.SESONGOBLAT)
        assertThat(resultat.fakta?.beløp).isEqualByComparingTo(BigDecimal("900"))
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
            privatBilVilkår(behandlingId = behandlingId, fom = 1 januar 2025, tom = 31 januar 2025, aktivitetId = aktivitet.globalId)

        every { behandlingService.hentSaksbehandling(behandlingId) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandlingId) } returns listOf(privatBilVilkår)

        val utenforPeriode = lagreVilkår.copy(fom = 1 januar 2026, tom = 31 januar 2026)

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy {
                service.opprettNyttVilkår(
                    nyttVilkår = utenforPeriode,
                    behandlingId = behandlingId,
                )
            }.withMessage("Perioden for piggdekkavgift må være innenfor en privatbilperiode for den valgte aktiviteten")
    }

    @Test
    fun `skal ikke godta at privatbilvilkår for en annen aktivitet dekker perioden`() {
        val behandling = saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        val privatBilVilkår =
            privatBilVilkår(behandlingId = behandling.id, fom = aktivitet.fom, tom = aktivitet.tom)
        val slettetMedRiktigAktivitet =
            privatBilVilkår(
                behandlingId = behandling.id,
                fom = aktivitet.fom,
                tom = aktivitet.tom,
                aktivitetId = aktivitet.globalId,
            ).copy(status = VilkårStatus.SLETTET, slettetKommentar = "Slettet")
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns listOf(privatBilVilkår, slettetMedRiktigAktivitet)

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår, behandling.id) }
            .withMessage("Perioden for piggdekkavgift må være innenfor en privatbilperiode for den valgte aktiviteten")
    }

    @Test
    fun `skal kunne bytte til en annen aktivitet med et dekkende privatbilvilkår`() {
        val behandling = saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        val nyAktivitet = aktivitet.copy(behandlingId = behandling.id, globalId = VilkårperiodeGlobalId.random())
        val privatBilVilkår =
            listOf(aktivitet.globalId, nyAktivitet.globalId).map { aktivitetId ->
                privatBilVilkår(behandlingId = behandling.id, fom = aktivitet.fom, tom = aktivitet.tom, aktivitetId = aktivitetId)
            }
        val opprinneligVilkår = slot<Vilkår>()
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns privatBilVilkår
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, behandling.id) } returns aktivitet.copy(behandlingId = behandling.id)
        every { vilkårperiodeService.hentAktivitet(nyAktivitet.globalId, behandling.id) } returns nyAktivitet
        every { vilkårRepository.insert(capture(opprinneligVilkår)) } answers { firstArg() }
        val opprettet = service.opprettNyttVilkår(lagreVilkår, behandling.id)

        every { vilkårRepository.findById(opprettet.id) } returns Optional.of(opprinneligVilkår.captured)
        every { vilkårRepository.update(any<Vilkår>()) } answers { firstArg() }
        val oppdatert = lagreVilkår.copy(fakta = lagreVilkår.fakta!!.copy(aktivitetId = nyAktivitet.globalId))
        val resultat = service.oppdaterVilkår(oppdatert, behandling.id, opprettet.id)

        assertThat(resultat.id).isEqualTo(opprettet.id)
        assertThat(resultat.fakta?.aktivitetId).isEqualTo(nyAktivitet.globalId)
    }

    @Test
    fun `skal avvise aktivitet som ikke finnes i behandlingen eller ikke er oppfylt`() {
        val behandling = saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        val privatBilVilkår =
            privatBilVilkår(behandlingId = behandling.id, fom = aktivitet.fom, tom = aktivitet.tom, aktivitetId = aktivitet.globalId)
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns listOf(privatBilVilkår)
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
        val behandling =
            saksbehandling(
                steg = StegType.VILKÅR,
                fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO),
            )
        val privatBilVilkår =
            privatBilVilkår(behandlingId = behandling.id, fom = 1 januar 2025, tom = 31 januar 2025, aktivitetId = aktivitet.globalId)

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
                fakta = null,
            )

        val resultat = service.opprettNyttVilkår(neiVilkår, behandling.id)

        assertThat(resultat.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(resultat.fakta).isNull()
        verify(exactly = 0) { vilkårperiodeService.hentAktivitet(any(), any()) }
    }

    @Test
    fun `skal feile når ja-svar mangler fakta`() {
        val behandling = saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns
            listOf(privatBilVilkår(behandling.id, aktivitet.fom, aktivitet.tom, aktivitet.globalId))
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, behandling.id) } returns aktivitet.copy(behandlingId = behandling.id)

        assertThatExceptionOfType(ApiFeil::class.java)
            .isThrownBy { service.opprettNyttVilkår(lagreVilkår.copy(fakta = null), behandling.id) }
            .withMessage(
                "Aktivitet, type oblat, beløp og vurdering må fylles ut når bruker har nødvendige utgifter til piggdekkavgift",
            )
    }

    @Test
    fun `skal feile når nei-svar har fakta`() {
        val behandling = saksbehandling(steg = StegType.VILKÅR, fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))
        every { behandlingService.hentSaksbehandling(behandling.id) } returns behandling
        every { vilkårRepository.findByBehandlingId(behandling.id) } returns
            listOf(privatBilVilkår(behandling.id, aktivitet.fom, aktivitet.tom, aktivitet.globalId))
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, behandling.id) } returns aktivitet.copy(behandlingId = behandling.id)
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
        behandlingId: BehandlingId,
        fom: LocalDate,
        tom: LocalDate,
        aktivitetId: VilkårperiodeGlobalId = dummyAktivitetId,
    ) = vilkårDagligReise(
        behandlingId = behandlingId,
        fom = fom,
        tom = tom,
        fakta =
            faktaPrivatBil(
                reiseperioder = listOf(faktaPrivatBil().faktaDelperioder.first().copy(fom = fom, tom = tom)),
            ).copy(aktivitetId = aktivitetId),
    ).mapTilVilkår()
}
