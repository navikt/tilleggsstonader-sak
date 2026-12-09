package no.nav.tilleggsstonader.sak.behandling

import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.tilUkeIÅr
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingRepository
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.fagsak.domain.Fagsaker
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.felles.domain.VedtaksperiodeId
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørelisteService
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørtDag
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørtDagStatus
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørtUke
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørtUkeStatus
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.GodkjentGjennomførtKjøring
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.TypeAvvikDag
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.UkeStatus
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.UtfyltDagAutomatiskVurdering
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtak
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vedtak.domain.ÅrsakOpphør
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.beregningsresultatForMåned
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.innvilgetVedtak
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.opphørVedtak
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.domain.BeregningsresultatPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.domain.VedtaksperiodeGrunnlag
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth

class BehandlingsoversiktServiceTest {
    val fagsakService = mockk<FagsakService>()
    val vedtakService = mockk<VedtakService>()
    val behandlingRepository = mockk<BehandlingRepository>()
    val avklartKjørelisteService = mockk<AvklartKjørelisteService>()

    val service =
        BehandlingsoversiktService(
            fagsakService = fagsakService,
            behandlingRepository = behandlingRepository,
            vedtakService = vedtakService,
            avklartKjørelisteService = avklartKjørelisteService,
        )

    val fagsak = fagsak()
    val behandling = behandling(fagsak)

    val vedtaksperiode =
        Vedtaksperiode(
            id = VedtaksperiodeId.random(),
            fom = LocalDate.of(2024, 3, 1),
            tom = LocalDate.of(2024, 3, 14),
            målgruppe = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
            aktivitet = AktivitetType.TILTAK,
        )

    val vedtaksperiodeGrunnlag =
        VedtaksperiodeGrunnlag(
            VedtaksperiodeBeregning(
                fom = LocalDate.of(2024, 3, 1),
                tom = LocalDate.of(2024, 3, 13),
                målgruppe = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
                aktivitet = AktivitetType.TILTAK,
            ),
            emptyList(),
            10,
        )
    val vedtaksperiodeGrunnlag2 =
        VedtaksperiodeGrunnlag(
            VedtaksperiodeBeregning(
                fom = LocalDate.of(2024, 3, 2),
                tom = LocalDate.of(2024, 3, 14),
                målgruppe = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
                aktivitet = AktivitetType.TILTAK,
            ),
            emptyList(),
            10,
        )
    val beregningsresultatForMåned =
        beregningsresultatForMåned(
            YearMonth.of(2024, 3),
            vedtaksperioder = listOf(vedtaksperiodeGrunnlag, vedtaksperiodeGrunnlag2),
        )
    val beregningsresultat = BeregningsresultatPassAvBarn(perioder = listOf(beregningsresultatForMåned))

    var vedtak: Vedtak =
        innvilgetVedtak(
            beregningsresultat = beregningsresultat,
            behandlingId = behandling.id,
            vedtaksperioder = listOf(vedtaksperiode),
        )

    @BeforeEach
    fun setUp() {
        every { fagsakService.finnFagsakerForFagsakPersonId(fagsak.fagsakPersonId) } returns
            Fagsaker(mapOf(fagsak.stønadstype to fagsak))
        every { behandlingRepository.findByFagsakId(fagsakId = fagsak.id) } returns listOf(behandling)
        every { fagsakService.erLøpende(fagsak.id) } returns true
        every { vedtakService.hentVedtak(any()) } answers { vedtak }
        every { avklartKjørelisteService.hentAvklarteUkerForBehandlinger(any()) } returns emptyList()
    }

    @Test
    fun `skal mappe behandling`() {
        val oversikt = service.hentOversikt(fagsak.fagsakPersonId)

        assertThat(oversikt.fagsakPersonId).isEqualTo(fagsak.fagsakPersonId)
        assertThat(oversikt.tilsynBarn!!.behandlinger).hasSize(1)
    }

    @Nested
    inner class Vedtaksperiode {
        @Test
        fun `vedtaksperioden skal mappes til min og max av vedtaksperiode fra beregningsresultatet`() {
            val oversikt = service.hentOversikt(fagsak.fagsakPersonId)

            val behandling = oversikt.tilsynBarn!!.behandlinger.single()
            assertThat(behandling.vedtaksperiode?.fom).isEqualTo(LocalDate.of(2024, 3, 1))
            assertThat(behandling.vedtaksperiode?.tom).isEqualTo(LocalDate.of(2024, 3, 14))
        }

        @Test
        fun `ved et opphør så skal vedtaksperiode være tom og opphørsdato skal være satt`() {
            every { behandlingRepository.findByFagsakId(fagsak.id) } returns
                listOf(behandling.copy(type = BehandlingType.REVURDERING))
            vedtak =
                opphørVedtak(
                    årsaker = listOf(ÅrsakOpphør.ENDRING_UTGIFTER),
                    begrunnelse = "opphør nuuuuu",
                    opphørsdato = LocalDate.of(2024, 4, 1),
                )

            val oversikt = service.hentOversikt(fagsak.fagsakPersonId)

            val behandling = oversikt.tilsynBarn!!.behandlinger.single()
            assertThat(behandling.vedtaksperiode?.fom).isNull()
            assertThat(behandling.vedtaksperiode?.tom).isNull()
        }
    }

    @Test
    fun `skal mappe ny kjorelisteuker kun for kjorelistebehandling`() {
        val dagligReiseFagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO)
        val kjørelisteBehandling = behandling(dagligReiseFagsak).copy(type = BehandlingType.KJØRELISTE)
        val revurdering = behandling(dagligReiseFagsak).copy(type = BehandlingType.REVURDERING)

        every { fagsakService.finnFagsakerForFagsakPersonId(dagligReiseFagsak.fagsakPersonId) } returns
            Fagsaker(mapOf(dagligReiseFagsak.stønadstype to dagligReiseFagsak))
        every { fagsakService.erLøpende(dagligReiseFagsak.id) } returns true
        every { behandlingRepository.findByFagsakId(dagligReiseFagsak.id) } returns listOf(kjørelisteBehandling, revurdering)
        every {
            avklartKjørelisteService.hentAvklarteUkerForBehandlinger(
                match { it == listOf(kjørelisteBehandling.id) },
            )
        } returns
            listOf(
                lagAvklartKjørtUke(kjørelisteBehandling.id, 16, AvklartKjørtUkeStatus.NY),
                lagAvklartKjørtUke(kjørelisteBehandling.id, 11, AvklartKjørtUkeStatus.NY),
                lagAvklartKjørtUke(kjørelisteBehandling.id, 14, AvklartKjørtUkeStatus.NY),
                lagAvklartKjørtUke(kjørelisteBehandling.id, 10, AvklartKjørtUkeStatus.ENDRET),
            )

        val oversikt = service.hentOversikt(dagligReiseFagsak.fagsakPersonId)

        val behandlinger = oversikt.dagligReiseTso!!.behandlinger
        val kjøreliste = behandlinger.single { it.type == BehandlingType.KJØRELISTE }
        val ikkeKjøreliste = behandlinger.single { it.type == BehandlingType.REVURDERING }

        assertThat(kjøreliste.ukenummerNyeKjørelister).containsExactly("11", "14", "16")
        assertThat(ikkeKjøreliste.ukenummerNyeKjørelister).isEmpty()
    }

    private fun lagAvklartKjørtUke(
        behandlingId: BehandlingId,
        ukeNummer: Int,
        avklartKjørtUkeStatus: AvklartKjørtUkeStatus,
    ): AvklartKjørtUke {
        val fom = (5 januar 2026).plusWeeks((ukeNummer - 2).toLong())
        val dag =
            AvklartKjørtDag(
                dato = fom,
                godkjentGjennomførtKjøring = GodkjentGjennomførtKjøring.JA,
                automatiskVurdering = UtfyltDagAutomatiskVurdering.OK,
                avvik = emptyList<TypeAvvikDag>(),
                avklartKjørtDagStatus = AvklartKjørtDagStatus.UENDRET,
            )
        return AvklartKjørtUke(
            behandlingId = behandlingId,
            kjørelisteId =
                no.nav.tilleggsstonader.sak.privatbil.KjørelisteId
                    .random(),
            reiseId =
                no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
                    .random(),
            fom = fom,
            tom = fom.plusDays(4),
            uke = fom.tilUkeIÅr(),
            status = UkeStatus.OK_AUTOMATISK,
            dager = setOf(dag),
            avklartKjørtUkeStatus = avklartKjørtUkeStatus,
        )
    }
}
