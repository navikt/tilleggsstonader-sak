package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.test.assertions.catchThrowableOfType
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vedtaksperiode
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vedtak.Beregningsomfang
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.Ekstrakostnader
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.Transportmiddel
import no.nav.tilleggsstonader.sak.vedtak.sats.SatsPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.sats.SatsPrivatBilProvider
import no.nav.tilleggsstonader.sak.vedtak.validering.VedtaksperiodeValideringService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.*
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class ReiseOppstartAvslutningHjemreiseBeregningServiceTest {
    private val vilkårService = mockk<VilkårService>()
    private val vedtaksperiodeValideringService = mockk<VedtaksperiodeValideringService>()
    private val satsPrivatBilProvider = mockk<SatsPrivatBilProvider>()

    private val beregningService =
        ReiseOppstartAvslutningHjemreiseBeregningService(
            vilkårService,
            vedtaksperiodeValideringService,
            satsPrivatBilProvider,
        )

    private val behandling = saksbehandling()

    private val vedtaksperioder =
        listOf(
            vedtaksperiode(fom = 1 januar 2025, tom = 31 januar 2025),
        )
    private val nødvendigUtgift = NødvendigUtgift(erUtgiftenNødvendig = SvarJaNei.JA, begrunnelse = null)

    @BeforeEach
    fun setup() {
        justRun {
            vedtaksperiodeValideringService.validerVedtaksperioder(any(), any(), any())
        }
    }

    @Test
    fun `beregner offentlig transport riktig for flere vilkår`() {
        val aktivitetId1 = VilkårperiodeGlobalId.random()
        val aktivitetId2 = VilkårperiodeGlobalId.random()
        val parentId1 = VilkårGlobalId.random()
        val parentId2 = VilkårGlobalId.random()
        every { vilkårService.hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id) } returns
            listOf(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    parentVilkår = parentId1,
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    fom = 1 januar 2025,
                    tom = 15 januar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 500.toBigDecimal(),
                            aktivitetId = aktivitetId1,
                            begrunnelse = null,
                        ),
                ),
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_HJEMREISE,
                    parentVilkår = parentId2,
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    fom = 16 januar 2025,
                    tom = 31 januar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.HJEMREISE,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 200.toBigDecimal(),
                            aktivitetId = aktivitetId2,
                            begrunnelse = null,
                        ),
                ),
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_HJEMREISE,
                    parentVilkår = parentId2,
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    fom = 20 januar 2025,
                    tom = 31 januar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = ReiseId.random(),
                            typeReiseformål = TypeReiseformål.HJEMREISE,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 300.toBigDecimal(),
                            aktivitetId = VilkårperiodeGlobalId.random(),
                            begrunnelse = null,
                        ),
                ),
            )

        val resultat =
            beregningService.beregn(
                behandling,
                vedtaksperioder,
                TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )

        assertThat(resultat.perioder).hasSize(2)

        val periodeMidlertidigBosted1 = resultat.perioder.single { it.globalId == parentId1 }
        assertThat(periodeMidlertidigBosted1.reiser).hasSize(1)

        with(periodeMidlertidigBosted1.reiser.single()) {
            assertThat(beløp).isEqualTo(500.toBigDecimal())
            assertThat(grunnlag.fom).isEqualTo(1 januar 2025)
            assertThat(grunnlag.transportmiddel).isEqualTo(Transportmiddel.OFFENTLIG_TRANSPORT)
            assertThat(grunnlag.typeReiseformål).isEqualTo(TypeReiseformål.OPPSTART)

        }

        val periodeMidlertidigBosted2 = resultat.perioder.single { it.globalId == parentId2 }
        assertThat(periodeMidlertidigBosted2.reiser).hasSize(2)
    }

    @Test
    fun `beregner begge reiser med riktig beløp når reisene overlapper`() {
        val aktivitetId = VilkårperiodeGlobalId.random()
        val reiseId1 = ReiseId.random()
        val reiseId2 = ReiseId.random()
        every { vilkårService.hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id) } returns
            listOf(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    parentVilkår = VilkårGlobalId.random(),
                    fom = 1 januar 2025,
                    tom = 20 januar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = reiseId1,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 500.toBigDecimal(),
                            aktivitetId = aktivitetId,
                            begrunnelse = null,
                        ),
                ),
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    parentVilkår = VilkårGlobalId.random(),
                    fom = 10 januar 2025,
                    tom = 31 januar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = reiseId2,
                            typeReiseformål = TypeReiseformål.AVSLUTNING,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 200.toBigDecimal(),
                            aktivitetId = aktivitetId,
                            begrunnelse = null,
                        ),
                ),
            )

        val result =
            beregningService.beregn(
                behandling,
                vedtaksperioder,
                TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )

        assertThat(result.perioder.flatMap { it.reiser }.map { it.reiseId to it.beløp })
            .containsExactlyInAnyOrder(reiseId1 to 500.toBigDecimal(), reiseId2 to 200.toBigDecimal())
    }

    @Test
    fun `beregner privat bil riktig for ett vilkår`() {
        val aktivitetId = VilkårperiodeGlobalId.random()
        every { vilkårService.hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id) } returns
            listOf(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    parentVilkår = VilkårGlobalId.random(),
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    fom = 1 januar 2025,
                    tom = 31 januar 2025,
                    fakta =
                        FaktaROAHPrivatBil(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.AVSLUTNING,
                            nødvendigUtgift = nødvendigUtgift,
                            reiseavstand = 20.toBigDecimal(),
                            aktivitetId = aktivitetId,
                            begrunnelse = null,
                        ),
                ),
            )
        every {
            satsPrivatBilProvider.finnRelevantKilometerSatsForPeriode(any())
        } returns SatsPrivatBil(1 januar 2025, tom = 31 januar 2025, beløp = 2.94.toBigDecimal())
        val result =
            beregningService.beregn(
                behandling,
                vedtaksperioder,
                TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )
        val privatBil = result.perioder.flatMap { it.reiser }
        assertThat(privatBil).hasSize(1)
        assertThat(privatBil.first().beløp).isEqualTo(59.toBigDecimal())
        assertThat(privatBil.first().grunnlag.typeReiseformål).isEqualTo(TypeReiseformål.AVSLUTNING)
        assertThat((privatBil.first().grunnlag as BeregningsgrunnlagPrivatBil).ekstrakostnader).isEqualTo(Ekstrakostnader())
    }

    @Test
    fun `alle fire ekstrakostnader inngår før en samlet HALF_UP avrunding`() {
        val kostnader =
            Ekstrakostnader(
                bompenger = BigDecimal("10.2"),
                fergekostnad = BigDecimal("20.2"),
                parkering = BigDecimal("30.2"),
                piggdekkavgift = BigDecimal("40.1"),
            )
        val resultat = beregnPrivatBil(kostnader)

        assertThat(resultat.beløp).isEqualTo(160.toBigDecimal())
        assertThat((resultat.grunnlag as BeregningsgrunnlagPrivatBil).ekstrakostnader).isEqualTo(kostnader)
    }

    @Test
    fun `normaliserer numerisk null til fraværende ekstrakostnader uten å endre fakta`() {
        val nullbeløp = listOf(null, BigDecimal.ZERO, BigDecimal("0.00"))
        nullbeløp.forEach { beløp ->
            val kostnader = Ekstrakostnader(beløp, beløp, beløp, beløp)
            val resultat = beregnPrivatBil(kostnader)

            assertThat((resultat.grunnlag as BeregningsgrunnlagPrivatBil).ekstrakostnader).isEqualTo(Ekstrakostnader())
            assertThat(resultat.beløp).isEqualTo(59.toBigDecimal())
            val fakta =
                vilkårService
                    .hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id)
                    .single()
                    .fakta as FaktaROAHPrivatBil
            assertThat(listOf(fakta.bompenger, fakta.fergekostnad, fakta.parkering, fakta.piggdekkavgift))
                .containsExactly(beløp, beløp, beløp, beløp)
        }
    }

    @Test
    fun `avviser ubekreftet kilometersats for privatbil`() {
        val feil = catchThrowableOfType<ApiFeil> { beregnPrivatBil(Ekstrakostnader(), bekreftet = false) }
        assertThat(feil.message).contains("Kilometersatsen for reiseperioden er ikke bekreftet")
    }

    private fun privatBilFakta(kostnader: Ekstrakostnader) =
        FaktaROAHPrivatBil(
            reiseId = ReiseId.random(),
            typeReiseformål = TypeReiseformål.AVSLUTNING,
            nødvendigUtgift = nødvendigUtgift,
            reiseavstand = 20.toBigDecimal(),
            aktivitetId = VilkårperiodeGlobalId.random(),
            bompenger = kostnader.bompenger,
            fergekostnad = kostnader.fergekostnad,
            parkering = kostnader.parkering,
            piggdekkavgift = kostnader.piggdekkavgift,
            begrunnelse = null,
        )

    private fun reisevilkår(
        fom: LocalDate,
        tom: LocalDate,
        fakta: VilkårFakta,
    ) = vilkår(
        behandlingId = behandling.id,
        type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
        resultat = Vilkårsresultat.OPPFYLT,
        status = VilkårStatus.NY,
        parentVilkår = VilkårGlobalId.random(),
        fom = fom,
        tom = tom,
        fakta = fakta,
    )

    private fun beregnPrivatBil(
        kostnader: Ekstrakostnader,
        bekreftet: Boolean = true,
    ) = run {
        every { vilkårService.hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id) } returns
            listOf(reisevilkår(1 januar 2025, 31 januar 2025, privatBilFakta(kostnader)))
        every { satsPrivatBilProvider.finnRelevantKilometerSatsForPeriode(any()) } returns
            SatsPrivatBil(1 januar 2025, 31 januar 2025, BigDecimal("2.94"), bekreftet = bekreftet)
        beregn().perioder.single().reiser.single()
    }

    private fun beregn() =
        beregningService.beregn(
            behandling,
            vedtaksperioder,
            TypeVedtak.INNVILGELSE,
            beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
        )

    @Test
    fun `filtrerer bort vilkår som ikke overlapper vedtaksperiodene`() {
        every { vilkårService.hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id) } returns
            listOf(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    parentVilkår = VilkårGlobalId.random(),
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    fom = 1 januar 2025,
                    tom = 31 januar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 300.toBigDecimal(),
                            aktivitetId = VilkårperiodeGlobalId.random(),
                            begrunnelse = null,
                        ),
                ),
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_HJEMREISE,
                    parentVilkår = VilkårGlobalId.random(),
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    fom = 1 februar 2025,
                    tom = 28 februar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 200.toBigDecimal(),
                            aktivitetId = VilkårperiodeGlobalId.random(),
                            begrunnelse = null,
                        ),
                ),
            )

        val result =
            beregningService.beregn(
                behandling,
                vedtaksperioder,
                TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )
        assertThat(result.perioder.flatMap { it.reiser }).hasSize(1)
    }

    @Test
    fun `kaster brukerfeil hvis reisen strekker seg utenfor vedtaksperioden`() {
        every { vilkårService.hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id) } returns
            listOf(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    parentVilkår = VilkårGlobalId.random(),
                    resultat = Vilkårsresultat.OPPFYLT,
                    status = VilkårStatus.NY,
                    fom = 1 januar 2025,
                    tom = 5 februar 2025,
                    fakta =
                        FaktaROAHOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            nødvendigUtgift = nødvendigUtgift,
                            utgifterOffentligTransport = 300.toBigDecimal(),
                            aktivitetId = VilkårperiodeGlobalId.random(),
                            begrunnelse = null,
                        ),
                ),
            )

        val feil =
            catchThrowableOfType<ApiFeil> {
                beregningService.beregn(
                    behandling,
                    vedtaksperioder,
                    TypeVedtak.INNVILGELSE,
                    beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
                )
            }

        assertThat(feil.message)
            .contains("strekker seg utenfor vedtaksperiodene")
    }

    @Test
    fun `kaster brukerfeil hvis ingen oppfylte vilkår`() {
        every { vilkårService.hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(behandling.id) } returns emptyList()

        val feil =
            catchThrowableOfType<ApiFeil> {
                beregningService.beregn(
                    behandling,
                    vedtaksperioder,
                    TypeVedtak.INNVILGELSE,
                    beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
                )
            }

        assertThat(feil.message)
            .contains("Det er ikke lagt inn noen oppfylte utgiftsperioder")
    }
}
