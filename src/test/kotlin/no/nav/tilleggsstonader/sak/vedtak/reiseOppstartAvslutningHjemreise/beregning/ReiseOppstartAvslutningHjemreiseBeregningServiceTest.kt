package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.test.assertions.catchThrowableOfType
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.Beregningsomfang
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.sats.SatsPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.sats.SatsPrivatBilProvider
import no.nav.tilleggsstonader.sak.vedtak.validering.VedtaksperiodeValideringService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.NødvendigUtgift
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.ROAHVilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaReiseROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ReiseOppstartAvslutningHjemreiseBeregningServiceTest {
    private val roahVilkårService = mockk<ROAHVilkårService>()
    private val vedtaksperiodeValideringService = mockk<VedtaksperiodeValideringService>()
    private val satsPrivatBilProvider = mockk<SatsPrivatBilProvider>()
    private val vilkårperiodeService = mockk<VilkårperiodeService>()

    private val beregningService =
        ReiseOppstartAvslutningHjemreiseBeregningService(
            roahVilkårService = roahVilkårService,
            vedtaksperiodeValideringService = vedtaksperiodeValideringService,
            satsPrivatBilProvider = satsPrivatBilProvider,
            vilkårperiodeService = vilkårperiodeService,
        )

    private val behandling = saksbehandling(fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO))

    private val vedtaksperioder =
        listOf(
            vedtaksperiode(fom = 1 januar 2025, tom = 31 januar 2025),
        )
    private val nødvendigUtgift =
        NødvendigUtgift(
            erUtgiftenNødvendig = no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei.JA,
            begrunnelse = null,
        )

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
        val paraplyId1 = VilkårGlobalId.random()
        val paraplyId2 = VilkårGlobalId.random()

        every { roahVilkårService.hentOppfylteParaplyvilkår(behandling.id) } returns
            listOf(
                paraply(
                    globalId = paraplyId1,
                    aktivitetId = aktivitetId1,
                    fom = 1 januar 2025,
                    tom = 15 januar 2025,
                    reiser =
                        listOf(
                            reise(
                                reiseId = dummyReiseId,
                                fom = 1 januar 2025,
                                tom = 15 januar 2025,
                                fakta =
                                    FaktaOffentligTransport(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        utgifterOffentligTransport = 500.toBigDecimal(),
                                        begrunnelse = "Dokumenterte billettutgifter",
                                    ),
                            ),
                        ),
                ),
                paraply(
                    globalId = paraplyId2,
                    aktivitetId = aktivitetId2,
                    fom = 16 januar 2025,
                    tom = 31 januar 2025,
                    reiser =
                        listOf(
                            reise(
                                reiseId = dummyReiseId,
                                fom = 16 januar 2025,
                                tom = 31 januar 2025,
                                fakta =
                                    FaktaOffentligTransport(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        utgifterOffentligTransport = 200.toBigDecimal(),
                                    ),
                            ),
                        ),
                ),
            )

        val result =
            beregningService.beregn(
                behandling = behandling,
                vedtaksperioder = vedtaksperioder,
                typeVedtak = TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )

        assertThat(result.perioder).hasSize(2)
        assertThat(result.perioder.map { it.tiltaksvariant }).containsOnlyNulls()
        verify(exactly = 0) { vilkårperiodeService.hentAktivitet(any(), any()) }

        val resultatParaply1 = result.perioder.single { it.globalId == paraplyId1 }
        assertThat(resultatParaply1.reiser).hasSize(1)
        with(resultatParaply1.reiser.single()) {
            assertThat(grunnlag.fom).isEqualTo(1 januar 2025)
            assertThat(beløp).isEqualTo(500.toBigDecimal())
            assertThat(grunnlag.begrunnelse).isEqualTo("Dokumenterte billettutgifter")
            assertThat(grunnlag.vedtaksperioder.map { it.id }).containsExactlyElementsOf(vedtaksperioder.map { it.id })
        }

        val resultatParaply2 = result.perioder.single { it.globalId == paraplyId2 }
        assertThat(resultatParaply2.reiser).hasSize(1)
        with(resultatParaply2.reiser.single()) {
            assertThat(grunnlag.fom).isEqualTo(16 januar 2025)
            assertThat(beløp).isEqualTo(200.toBigDecimal())
            assertThat(grunnlag.begrunnelse).isNull()
        }

        val dto = result.tilDto(Beregningsplan(Beregningsomfang.ALLE_PERIODER))
        val periodeDto =
            dto.perioder
                .first()
                .reiser
                .single()
                .grunnlag.vedtaksperioder
                .single()
        assertThat(periodeDto.målgruppeType).isEqualTo(vedtaksperioder.single().målgruppe)
        assertThat(periodeDto.aktivitetType).isEqualTo(vedtaksperioder.single().aktivitet)
        assertThat(dto.perioder.flatMap { it.reiser }.map { it.grunnlag.begrunnelse })
            .containsExactly("Dokumenterte billettutgifter", null)
        assertThat(
            dto.perioder
                .first()
                .reiser
                .single()
                .grunnlag.vedtaksperioder
                .map { it.id },
        ).containsExactlyElementsOf(vedtaksperioder.map { it.id })
    }

    @Test
    fun `beregner begge reiser med riktig beløp når reisene overlapper`() {
        val aktivitetId = VilkårperiodeGlobalId.random()
        val reiseId1 = ReiseId.random()
        val reiseId2 = ReiseId.random()
        every { roahVilkårService.hentOppfylteParaplyvilkår(behandling.id) } returns
            listOf(
                paraply(
                    aktivitetId = aktivitetId,
                    fom = 1 januar 2025,
                    tom = 31 januar 2025,
                    reiser =
                        listOf(
                            reise(
                                reiseId = reiseId1,
                                fom = 1 januar 2025,
                                tom = 20 januar 2025,
                                fakta =
                                    FaktaOffentligTransport(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        utgifterOffentligTransport = 500.toBigDecimal(),
                                    ),
                            ),
                            reise(
                                reiseId = reiseId2,
                                fom = 10 januar 2025,
                                tom = 31 januar 2025,
                                fakta =
                                    FaktaOffentligTransport(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        utgifterOffentligTransport = 200.toBigDecimal(),
                                    ),
                            ),
                        ),
                ),
            )

        val result =
            beregningService.beregn(
                behandling = behandling,
                vedtaksperioder = vedtaksperioder,
                typeVedtak = TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )

        assertThat(result.perioder.flatMap { it.reiser }.map { it.reiseId to it.beløp })
            .containsExactlyInAnyOrder(reiseId1 to 500.toBigDecimal(), reiseId2 to 200.toBigDecimal())
    }

    @Test
    fun `beregner privat bil riktig for ett vilkår`() {
        val aktivitetId = VilkårperiodeGlobalId.random()
        every { roahVilkårService.hentOppfylteParaplyvilkår(behandling.id) } returns
            listOf(
                paraply(
                    aktivitetId = aktivitetId,
                    fom = 1 januar 2025,
                    tom = 31 januar 2025,
                    reiser =
                        listOf(
                            reise(
                                reiseId = dummyReiseId,
                                fom = 1 januar 2025,
                                tom = 31 januar 2025,
                                fakta =
                                    FaktaPrivatBil(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        reiseavstand = 20.toBigDecimal(),
                                        begrunnelse = "Utgifter til privat bil",
                                    ),
                            ),
                        ),
                ),
            )
        every {
            satsPrivatBilProvider.finnRelevantKilometerSatsForPeriode(any())
        } returns SatsPrivatBil(1 januar 2025, tom = 31 januar 2025, beløp = 2.94.toBigDecimal())

        val resultat =
            beregningService.beregn(
                behandling = behandling,
                vedtaksperioder = vedtaksperioder,
                typeVedtak = TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )

        assertThat(resultat.perioder).hasSize(1)
        assertThat(resultat.perioder.single().reiser).hasSize(1)

        with(
            resultat.perioder
                .single()
                .reiser
                .single(),
        ) {
            assertThat(beløp).isEqualTo(59.toBigDecimal())
            assertThat(reiseId).isEqualTo(dummyReiseId)
            assertThat(grunnlag.begrunnelse).isEqualTo("Utgifter til privat bil")
            assertThat(grunnlag.vedtaksperioder.map { it.id }).containsExactlyElementsOf(vedtaksperioder.map { it.id })
        }

        val dto = resultat.tilDto(Beregningsplan(Beregningsomfang.ALLE_PERIODER))
        val periodeDto =
            dto.perioder
                .single()
                .reiser
                .single()
                .grunnlag.vedtaksperioder
                .single()
        assertThat(periodeDto.målgruppeType).isEqualTo(vedtaksperioder.single().målgruppe)
        assertThat(periodeDto.aktivitetType).isEqualTo(vedtaksperioder.single().aktivitet)
        assertThat(
            dto.perioder
                .single()
                .reiser
                .single()
                .grunnlag.begrunnelse,
        ).isEqualTo("Utgifter til privat bil")
        assertThat(
            dto.perioder
                .single()
                .reiser
                .single()
                .grunnlag.vedtaksperioder
                .map { it.id },
        ).containsExactlyElementsOf(vedtaksperioder.map { it.id })
    }

    @Test
    fun `filtrerer bort vilkår som ikke overlapper vedtaksperiodene`() {
        every { roahVilkårService.hentOppfylteParaplyvilkår(behandling.id) } returns
            listOf(
                paraply(
                    aktivitetId = VilkårperiodeGlobalId.random(),
                    fom = 1 januar 2025,
                    tom = 31 januar 2025,
                    reiser =
                        listOf(
                            reise(
                                reiseId = dummyReiseId,
                                fom = 1 januar 2025,
                                tom = 31 januar 2025,
                                fakta =
                                    FaktaOffentligTransport(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        utgifterOffentligTransport = 300.toBigDecimal(),
                                    ),
                            ),
                        ),
                ),
                paraply(
                    aktivitetId = VilkårperiodeGlobalId.random(),
                    fom = 1 februar 2025,
                    tom = 28 februar 2025,
                    reiser =
                        listOf(
                            reise(
                                reiseId = dummyReiseId,
                                fom = 1 februar 2025,
                                tom = 28 februar 2025,
                                fakta =
                                    FaktaOffentligTransport(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        utgifterOffentligTransport = 200.toBigDecimal(),
                                    ),
                            ),
                        ),
                ),
            )

        val result =
            beregningService.beregn(
                behandling = behandling,
                vedtaksperioder = vedtaksperioder,
                typeVedtak = TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )

        assertThat(result.perioder.flatMap { it.reiser }).hasSize(1)
    }

    @Test
    fun `kaster brukerfeil hvis reisen strekker seg utenfor vedtaksperioden`() {
        every { roahVilkårService.hentOppfylteParaplyvilkår(behandling.id) } returns
            listOf(
                paraply(
                    aktivitetId = VilkårperiodeGlobalId.random(),
                    fom = 1 januar 2025,
                    tom = 5 februar 2025,
                    reiser =
                        listOf(
                            reise(
                                reiseId = dummyReiseId,
                                fom = 1 januar 2025,
                                tom = 5 februar 2025,
                                fakta =
                                    FaktaOffentligTransport(
                                        typeReiseformål = TypeReiseformål.HJEMREISE,
                                        nødvendigUtgift = nødvendigUtgift,
                                        utgifterOffentligTransport = 300.toBigDecimal(),
                                    ),
                            ),
                        ),
                ),
            )

        val feil =
            catchThrowableOfType<ApiFeil> {
                beregningService.beregn(
                    behandling = behandling,
                    vedtaksperioder = vedtaksperioder,
                    typeVedtak = TypeVedtak.INNVILGELSE,
                    beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
                )
            }

        assertThat(feil.message)
            .contains("strekker seg utenfor vedtaksperiodene")
    }

    @Test
    fun `kaster brukerfeil hvis ingen oppfylte vilkår`() {
        every { roahVilkårService.hentOppfylteParaplyvilkår(behandling.id) } returns emptyList()

        val feil =
            catchThrowableOfType<ApiFeil> {
                beregningService.beregn(
                    behandling = behandling,
                    vedtaksperioder = vedtaksperioder,
                    typeVedtak = TypeVedtak.INNVILGELSE,
                    beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
                )
            }

        assertThat(feil.message)
            .contains("Det finnes ingen reiser innenfor vedtaksperiodene som er oppfylt")
    }

    @Test
    fun `lagrer tiltaksvariant fra tilknyttet aktivitet i beregningsresultatet for TSR`() {
        val tsrBehandling = behandling.copy(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR)
        val aktivitet =
            VilkårperiodeTestUtil.aktivitet(
                behandlingId = tsrBehandling.id,
                tiltaksvariant = TypeAktivitet.GRUPPEAMO,
            )
        val vilkår =
            paraply(
                aktivitetId = aktivitet.globalId,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                reiser =
                    listOf(
                        reise(
                            reiseId = dummyReiseId,
                            fom = 1 januar 2025,
                            tom = 31 januar 2025,
                            fakta =
                                FaktaOffentligTransport(
                                    typeReiseformål = TypeReiseformål.HJEMREISE,
                                    nødvendigUtgift = nødvendigUtgift,
                                    utgifterOffentligTransport = 300.toBigDecimal(),
                                ),
                        ),
                    ),
            )
        every { roahVilkårService.hentOppfylteParaplyvilkår(tsrBehandling.id) } returns listOf(vilkår)
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, tsrBehandling.id) } returns aktivitet

        val resultat =
            beregningService.beregn(
                behandling = tsrBehandling,
                vedtaksperioder = vedtaksperioder,
                typeVedtak = TypeVedtak.INNVILGELSE,
                beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
            )

        assertThat(resultat.perioder.single().tiltaksvariant).isEqualTo(TypeAktivitet.GRUPPEAMO)
    }

    @Test
    fun `avviser beregning for TSR når tilknyttet aktivitet mangler tiltaksvariant`() {
        val tsrBehandling = behandling.copy(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR)
        val aktivitet = VilkårperiodeTestUtil.aktivitet(behandlingId = tsrBehandling.id, tiltaksvariant = null)
        val vilkår =
            paraply(
                aktivitetId = aktivitet.globalId,
                fom = 1 januar 2025,
                tom = 31 januar 2025,
                reiser =
                    listOf(
                        reise(
                            reiseId = dummyReiseId,
                            fom = 1 januar 2025,
                            tom = 31 januar 2025,
                            fakta =
                                FaktaOffentligTransport(
                                    typeReiseformål = TypeReiseformål.HJEMREISE,
                                    nødvendigUtgift = nødvendigUtgift,
                                    utgifterOffentligTransport = 300.toBigDecimal(),
                                ),
                        ),
                    ),
            )
        every { roahVilkårService.hentOppfylteParaplyvilkår(tsrBehandling.id) } returns listOf(vilkår)
        every { vilkårperiodeService.hentAktivitet(aktivitet.globalId, tsrBehandling.id) } returns aktivitet

        val feil =
            catchThrowableOfType<Feil> {
                beregningService.beregn(
                    behandling = tsrBehandling,
                    vedtaksperioder = vedtaksperioder,
                    typeVedtak = TypeVedtak.INNVILGELSE,
                    beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
                )
            }

        assertThat(feil.message).contains("mangler tiltaksvariant")
    }

    private fun paraply(
        globalId: VilkårGlobalId = VilkårGlobalId.random(),
        aktivitetId: VilkårperiodeGlobalId,
        fom: java.time.LocalDate,
        tom: java.time.LocalDate,
        reiser: List<VilkårReise>,
        resultat: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
    ) = VilkårMidlertidigBosted(
        globalId = globalId,
        behandlingId = behandling.id,
        aktivitetId = aktivitetId,
        fom = fom,
        tom = tom,
        resultat = resultat,
        status = VilkårStatus.NY,
        delvilkårsett = emptyList(),
        fakta =
            FaktaMidlertidigBosted(
                fraAdresse = "Fra",
                tilAdresse = "Til",
                antallHjemreiserOrdinærKvote = if (resultat == Vilkårsresultat.OPPFYLT) 6 else null,
                begrunnelseAntallHjemreiser = if (resultat == Vilkårsresultat.OPPFYLT) "Begrunnelse" else null,
            ),
        reiser = reiser,
    )

    private fun reise(
        reiseId: ReiseId,
        fom: java.time.LocalDate,
        tom: java.time.LocalDate,
        fakta: FaktaReiseROAH,
        resultat: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
        status: VilkårStatus = VilkårStatus.NY,
        paraplyvilkåretsResultat: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
    ) = VilkårReise(
        reiseId = reiseId,
        fom = fom,
        tom = tom,
        egenVurdering = resultat,
        paraplyvilkåretsResultat = paraplyvilkåretsResultat,
        status = status,
        delvilkårsett = emptyList(),
        fakta = fakta,
    )
}
