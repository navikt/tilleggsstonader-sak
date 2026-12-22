package no.nav.tilleggsstonader.sak.behandling.oppsummering

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.felles.domain.VedtaksperiodeId
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vedtak.VedtakRepository
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.domain.ÅrsakAvslag
import no.nav.tilleggsstonader.sak.vedtak.domain.ÅrsakOpphør
import no.nav.tilleggsstonader.sak.vedtak.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.avslagVedtak
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.innvilgetVedtak
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.opphørVedtak
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.aktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate

class BehandlingOppsummeringServiceTest : CleanDatabaseIntegrationTest() {
    @Autowired
    lateinit var behandlingOppsummeringService: BehandlingOppsummeringService

    @Autowired
    lateinit var vilkårperiodeRepository: VilkårperiodeRepository

    @Autowired
    lateinit var vilkårRepository: VilkårRepository

    @Autowired
    lateinit var vedtakRepository: VedtakRepository

    @Test
    fun `skal returnere false på at det finnes data å oppsummere om behandling ikke inneholder noe data`() {
        val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling = behandling())

        val behandlingOppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)

        assertThat(behandlingOppsummering.finnesDataÅOppsummere()).isFalse()
        assertThat(behandlingOppsummering.aktiviteter).isEmpty()
        assertThat(behandlingOppsummering.målgrupper).isEmpty()
        assertThat(behandlingOppsummering.vilkår).isEmpty()
    }

    @Nested
    inner class OppsummeringStønadsvilkår {
        @Test
        fun `skal slå sammen sammenhengende vilkår med like verdier`() {
            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling = behandling())
            val barn1 = BarnId.random()

            vilkårRepository.insertAll(
                listOf(
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.PASS_BARN,
                        barnId = barn1,
                        fom = LocalDate.of(2025, 1, 1),
                        tom = LocalDate.of(2025, 1, 31),
                    ),
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.PASS_BARN,
                        barnId = barn1,
                        fom = LocalDate.of(2025, 2, 1),
                        tom = LocalDate.of(2025, 2, 28),
                    ),
                ),
            )

            val behandlingOppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)

            assertThat(behandlingOppsummering.finnesDataÅOppsummere()).isTrue()
            assertThat(behandlingOppsummering.vilkår).hasSize(1)
            assertThat(behandlingOppsummering.vilkår[0].barnId).isEqualTo(barn1)
            assertThat(behandlingOppsummering.vilkår[0].vilkår).hasSize(1)
        }

        @Test
        fun `skal oppsummere reiser som barn av paraplyvilkåret`() {
            val behandling =
                testoppsettService.opprettBehandlingMedFagsak(
                    behandling = behandling(),
                    stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                )
            val parentVilkår = VilkårGlobalId.random()
            val typeReiseformål = TypeReiseformål.HJEMREISE

            vilkårRepository.insertAll(
                listOf(
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
                        fom = 1 januar 2025,
                        tom = 31 januar 2025,
                    ).copy(
                        globalId = parentVilkår,
                        fakta =
                            FaktaROAHMidlertidigBosted(
                                aktivitetId = VilkårperiodeGlobalId.random(),
                                fraAdresse = "Adresse fra",
                                tilAdresse = "Adresse til",
                                antallHjemreiserOrdinærKvote = 6,
                                begrunnelseAntallHjemreiser = "Begrunnelse",
                            ),
                    ),
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.ROAH_HJEMREISE,
                        fom = 1 januar 2025,
                        tom = 15 januar 2025,
                    ).copy(
                        globalId = VilkårGlobalId.random(),
                        parentVilkår = parentVilkår,
                        fakta =
                            FaktaROAHUbestemt(
                                reiseId = ReiseId.random(),
                                aktivitetId = VilkårperiodeGlobalId.random(),
                                typeReiseformål = typeReiseformål,
                            ),
                    ),
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.ROAH_HJEMREISE,
                        fom = 16 januar 2025,
                        tom = 31 januar 2025,
                    ).copy(
                        globalId = VilkårGlobalId.random(),
                        parentVilkår = parentVilkår,
                        fakta =
                            FaktaROAHUbestemt(
                                reiseId = ReiseId.random(),
                                aktivitetId = VilkårperiodeGlobalId.random(),
                                typeReiseformål = typeReiseformål,
                            ),
                    ),
                ),
            )

            val oppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)
            assertThat(oppsummering.vilkår).hasSize(1)
            val oppsummertParaplyvilkår =
                oppsummering.vilkår
                    .single()
                    .vilkår
                    .single()
            val oppsummerteReiser = oppsummertParaplyvilkår.undervilkår

            assertThat(oppsummerteReiser).hasSize(2)
            assertThat(oppsummerteReiser.map { it.fom }).containsExactly(1 januar 2025, 16 januar 2025)
            assertThat(oppsummerteReiser.map { it.typeReiseformål }).containsOnly(typeReiseformål)
        }

        @Test
        fun `reise under paraplyvilkår som ikke er oppfylt, oppsummeres som ikke oppfylt`() {
            val behandling =
                testoppsettService.opprettBehandlingMedFagsak(
                    behandling = behandling(),
                    stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                )
            val parentVilkår = VilkårGlobalId.random()

            vilkårRepository.insertAll(
                listOf(
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
                        resultat = Vilkårsresultat.IKKE_OPPFYLT,
                        fom = 1 januar 2025,
                        tom = 31 januar 2025,
                    ).copy(
                        globalId = parentVilkår,
                        fakta =
                            FaktaROAHMidlertidigBosted(
                                aktivitetId = VilkårperiodeGlobalId.random(),
                                fraAdresse = "Adresse fra",
                                tilAdresse = "Adresse til",
                            ),
                    ),
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.ROAH_HJEMREISE,
                        resultat = Vilkårsresultat.OPPFYLT,
                        fom = 10 januar 2025,
                        tom = 12 januar 2025,
                    ).copy(
                        globalId = VilkårGlobalId.random(),
                        parentVilkår = parentVilkår,
                        fakta =
                            FaktaROAHUbestemt(
                                reiseId = ReiseId.random(),
                                aktivitetId = VilkårperiodeGlobalId.random(),
                                typeReiseformål = TypeReiseformål.HJEMREISE,
                            ),
                    ),
                ),
            )

            val oppsummertReise =
                behandlingOppsummeringService
                    .hentBehandlingOppsummering(behandling.id)
                    .vilkår
                    .single()
                    .vilkår
                    .single()
                    .undervilkår
                    .single()

            assertThat(oppsummertReise.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        }
    }

    @Nested
    inner class OppsummerVedtak {
        @Test
        fun `skal inneholde vedtaksperioder dersom det er en innvilgelse`() {
            val vedtaksperioder =
                listOf(
                    Vedtaksperiode(
                        id = VedtaksperiodeId.random(),
                        fom = LocalDate.of(2025, 1, 1),
                        tom = LocalDate.of(2025, 1, 31),
                        målgruppe = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
                        aktivitet = AktivitetType.TILTAK,
                    ),
                    Vedtaksperiode(
                        id = VedtaksperiodeId.random(),
                        fom = LocalDate.of(2025, 2, 1),
                        tom = LocalDate.of(2025, 2, 28),
                        målgruppe = FaktiskMålgruppe.ENSLIG_FORSØRGER,
                        aktivitet = AktivitetType.UTDANNING,
                    ),
                )
            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())
            vedtakRepository.insert(
                innvilgetVedtak(behandlingId = behandling.id, vedtaksperioder = vedtaksperioder),
            )

            val behandlingsoppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)

            assertThat(behandlingsoppsummering.vedtak).isInstanceOf(OppsummertVedtakInnvilgelse::class.java)

            val oppsummertInnvilgelse = behandlingsoppsummering.vedtak as OppsummertVedtakInnvilgelse

            assertThat(oppsummertInnvilgelse.vedtaksperioder).isEqualTo(vedtaksperioder.tilDto())
        }

        @Test
        fun `skal inneholde årsaker dersom det er et avslag`() {
            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())
            val årsakerAvslag = listOf(ÅrsakAvslag.INGEN_AKTIVITET, ÅrsakAvslag.IKKE_I_MÅLGRUPPE)

            vedtakRepository.insert(
                avslagVedtak(behandlingId = behandling.id, årsaker = årsakerAvslag, begrunnelse = "begrunnelse"),
            )

            val behandlingsoppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)

            assertThat(behandlingsoppsummering.vedtak).isInstanceOf(OppsummertVedtakAvslag::class.java)
            assertThat((behandlingsoppsummering.vedtak as OppsummertVedtakAvslag).årsaker).isEqualTo(årsakerAvslag)
        }

        @Test
        fun `skal inneholde årsaker og opphørsdato dersom det er et opphør`() {
            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())
            val årsakerOpphør = listOf(ÅrsakOpphør.ENDRING_AKTIVITET)
            val opphørsdato = LocalDate.now()

            vedtakRepository.insert(
                opphørVedtak(
                    behandlingId = behandling.id,
                    årsaker = årsakerOpphør,
                    begrunnelse = "begrunnelse",
                    opphørsdato = LocalDate.now(),
                ),
            )

            val behandlingsoppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)

            assertThat(behandlingsoppsummering.vedtak).isInstanceOf(OppsummertVedtakOpphør::class.java)

            val opphørVedtak = behandlingsoppsummering.vedtak as OppsummertVedtakOpphør
            assertThat(opphørVedtak.årsaker).isEqualTo(årsakerOpphør)
            assertThat(opphørVedtak.opphørsdato).isEqualTo(opphørsdato)
        }
    }

    @Nested
    inner class AvkortVedTidligsteEndring {
        @Test
        fun `skal beholde hele perioden om den overlapper med tidligsteEndring datoen`() {
            val behandling = testoppsettService.lagBehandlingOgRevurdering()
            vedtakRepository.insert(innvilgetVedtak(behandlingId = behandling.id, tidligsteEndring = LocalDate.of(2025, 1, 1)))
            vilkårperiodeRepository.insert(
                aktivitet(
                    behandlingId = behandling.id,
                    fom = LocalDate.of(2024, 8, 1),
                    tom = LocalDate.of(2025, 6, 30),
                ),
            )

            val oppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)
            assertThat(oppsummering.finnesDataÅOppsummere()).isTrue()
            assertThat(oppsummering.aktiviteter).hasSize(1)
            assertThat(oppsummering.aktiviteter[0].fom).isEqualTo(LocalDate.of(2024, 8, 1))
        }

        @Test
        fun `paraplyvilkår skal fjernes helt fra oppsummeringen om det er før tidligsteEndring`() {
            val behandling =
                testoppsettService.opprettBehandlingMedFagsak(
                    behandling = behandling(),
                    stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                )
            vedtakRepository.insert(innvilgetVedtak(behandlingId = behandling.id, tidligsteEndring = LocalDate.of(2025, 1, 1)))
            vilkårRepository.insert(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
                    resultat = Vilkårsresultat.IKKE_OPPFYLT,
                    fom = LocalDate.of(2024, 10, 1),
                    tom = LocalDate.of(2024, 11, 30),
                ).copy(
                    fakta =
                        FaktaROAHMidlertidigBosted(
                            aktivitetId = VilkårperiodeGlobalId.random(),
                            fraAdresse = "Adresse fra",
                            tilAdresse = "Adresse til",
                        ),
                ),
            )

            val oppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)

            assertThat(oppsummering.vilkår).isEmpty()
        }

        @Test
        fun `stønadsvilkår skal fjernes helt fra oppsummeringen om det er før tidligsteEndring`() {
            val behandling = testoppsettService.lagBehandlingOgRevurdering()
            vedtakRepository.insert(innvilgetVedtak(behandlingId = behandling.id, tidligsteEndring = LocalDate.of(2025, 1, 1)))

            vilkårRepository.insertAll(
                listOf(
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.LØPENDE_UTGIFTER_EN_BOLIG,
                        barnId = null,
                        fom = LocalDate.of(2024, 12, 1),
                        tom = LocalDate.of(2025, 1, 31),
                    ),
                    vilkår(
                        behandlingId = behandling.id,
                        type = VilkårType.LØPENDE_UTGIFTER_TO_BOLIGER,
                        barnId = null,
                        fom = LocalDate.of(2024, 10, 1),
                        tom = LocalDate.of(2024, 11, 30),
                    ),
                ),
            )

            val oppsummering = behandlingOppsummeringService.hentBehandlingOppsummering(behandling.id)
            assertThat(oppsummering.finnesDataÅOppsummere()).isTrue()
            assertThat(oppsummering.vilkår).hasSize(1)
            assertThat(oppsummering.vilkår[0].type).isEqualTo(VilkårType.LØPENDE_UTGIFTER_EN_BOLIG)

            // Dato skal ikke kuttes
            assertThat(oppsummering.vilkår[0].vilkår[0].fom).isEqualTo(LocalDate.of(2024, 12, 1))
        }
    }
}
