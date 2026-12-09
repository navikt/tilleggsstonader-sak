package no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag

import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagBarnAndreForeldreSaksinformasjonMapper.mapBarnAndreForeldreSaksinformasjon
import no.nav.tilleggsstonader.sak.vedtak.Beregningsomfang
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelsePassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtaksperiodeBeregningTestUtil.vedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.beregningsgrunnlag
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.beregningsresultatForMåned
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.vedtaksperiodeGrunnlag
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.domain.BeregningsresultatPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.domain.UtgiftBarn
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FaktaGrunnlagBarnAndreForeldreSaksinformasjonMapperTest {
    val identBarn1 = "barn1"
    val identBarn2 = "barn2"
    val identAnnenForeldre1 = "forelder"

    val barnId1 = BarnId.random()
    val barnId1FraTidligereVedtak = BarnId.random()
    val barnId2 = BarnId.random()
    val mapBarnIdTilIdent = mapOf(barnId1 to identBarn1, barnId2 to identBarn2)

    val behandlingId = BehandlingId.random()

    @Test
    fun `skal knytte EF-oppslag til riktig forelder og barn uten TS-sak`() {
        val efResultat =
            BarnetilsynEF(
                perioder = listOf(PeriodeBarnetilsynEF(fom = 1 januar 2026, tom = 31 januar 2026)),
                hentetFom = 1 januar 2023,
                hentetTom = 1 januar 2027,
            )
        val tomtResultat = efResultat.copy(perioder = emptyList())

        val resultat =
            mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandlingId,
                barnAnnenForelder = mapOf(identBarn1 to listOf("forelder1"), identBarn2 to listOf("forelder2")),
                behandlingsinformasjonAnnenForelder = emptyList(),
                barnetilsynEF = mapOf("forelder1" to efResultat, "forelder2" to tomtResultat),
            ).associateBy { it.data.identBarn }

        val forelder1 =
            resultat
                .getValue(identBarn1)
                .data.andreForeldre
                .single()
        val forelder2 =
            resultat
                .getValue(identBarn2)
                .data.andreForeldre
                .single()
        assertThat(forelder1.barnetilsynEF).isEqualTo(efResultat)
        assertThat(forelder2.barnetilsynEF).isEqualTo(tomtResultat)
        assertThat(forelder1.vedtaksperioderBarn).isEmpty()
        assertThat(forelder2.vedtaksperioderBarn).isEmpty()
        assertThat(forelder1.harBehandlingUnderArbeid).isFalse()
    }

    @Test
    fun `skal mappe behandlingsinformasjon til FaktaGrunnlag og slå sammen vedtaksperioder hvis de er påfølgende`() {
        val barnAnnenForelder = mapOf(identBarn1 to listOf(identAnnenForeldre1))

        val vedtak = lagVedtak()

        val behandlingsinformasjonAnnenForelder =
            BehandlingsinformasjonAnnenForelder(
                identForelder = identAnnenForeldre1,
                finnesIkkeFerdigstiltBehandling = true,
                iverksattBehandling =
                    BehandlingsinformasjonAnnenForelder.IverksattBehandlingForelder(
                        barnFraTidligereVedtak = mapBarnIdTilIdent,
                        tidligereVedtak = vedtak,
                    ),
            )
        val resultat =
            mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandlingId,
                barnAnnenForelder = barnAnnenForelder,
                behandlingsinformasjonAnnenForelder = listOf(behandlingsinformasjonAnnenForelder),
            )
        with(resultat.single()) {
            assertThat(this.type).isEqualTo(TypeFaktaGrunnlag.BARN_ANDRE_FORELDRE_SAKSINFORMASJON)
            assertThat(this.typeId).isEqualTo(identBarn1)
            assertThat(this.data.identBarn).isEqualTo(identBarn1)
            with(this.data.andreForeldre.single()) {
                assertThat(this.ident).isEqualTo(identAnnenForeldre1)
                assertThat(this.harBehandlingUnderArbeid).isTrue()
                assertThat(this.vedtaksperioderBarn)
                    .containsExactly(Datoperiode(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 4)))
            }
        }
    }

    @Test
    fun `skal mappe behandlingsinformasjon til FaktaGrunnlag og slå sammen vedtaksperioder når samme barn har to barnId'er`() {
        val barnAnnenForelder = mapOf(identBarn1 to listOf(identAnnenForeldre1))
        val mapBarnIdTilIdent =
            mapOf(
                barnId1 to identBarn1,
                barnId1FraTidligereVedtak to identBarn1,
                barnId2 to identBarn2,
            )

        val vedtak = lagVedtakMedSammeBarnMedForskjelligeBarnId()

        val behandlingsinformasjonAnnenForelder =
            BehandlingsinformasjonAnnenForelder(
                identForelder = identAnnenForeldre1,
                finnesIkkeFerdigstiltBehandling = true,
                iverksattBehandling =
                    BehandlingsinformasjonAnnenForelder.IverksattBehandlingForelder(
                        barnFraTidligereVedtak = mapBarnIdTilIdent,
                        tidligereVedtak = vedtak,
                    ),
            )
        val resultat =
            mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandlingId,
                barnAnnenForelder = barnAnnenForelder,
                behandlingsinformasjonAnnenForelder = listOf(behandlingsinformasjonAnnenForelder),
            )
        with(resultat.single()) {
            assertThat(this.type).isEqualTo(TypeFaktaGrunnlag.BARN_ANDRE_FORELDRE_SAKSINFORMASJON)
            assertThat(this.typeId).isEqualTo(identBarn1)
            assertThat(this.data.identBarn).isEqualTo(identBarn1)
            with(this.data.andreForeldre.single()) {
                assertThat(this.ident).isEqualTo(identAnnenForeldre1)
                assertThat(this.harBehandlingUnderArbeid).isTrue()
                assertThat(this.vedtaksperioderBarn)
                    .containsExactly(Datoperiode(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 4)))
            }
        }
    }

    @Test
    fun `skal mappe alle barn hvis det finnes flere barn`() {
        val barnAnnenForelder =
            mapOf(
                identBarn1 to listOf(identAnnenForeldre1),
                identBarn2 to listOf(identAnnenForeldre1),
            )

        val vedtak = lagVedtak()

        val behandlingsinformasjonAnnenForelder =
            BehandlingsinformasjonAnnenForelder(
                identForelder = identAnnenForeldre1,
                finnesIkkeFerdigstiltBehandling = true,
                iverksattBehandling =
                    BehandlingsinformasjonAnnenForelder.IverksattBehandlingForelder(
                        barnFraTidligereVedtak = mapBarnIdTilIdent,
                        tidligereVedtak = vedtak,
                    ),
            )
        val resultat =
            mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandlingId,
                barnAnnenForelder = barnAnnenForelder,
                behandlingsinformasjonAnnenForelder = listOf(behandlingsinformasjonAnnenForelder),
            )

        assertThat(resultat).hasSize(2)
    }

    @Test
    fun `skal returnere tom liste med vedtaksperioder hvis annen forelder ikke har vedtak`() {
        val barnAnnenForelder =
            mapOf(
                identBarn1 to listOf(identAnnenForeldre1),
            )
        val resultat =
            mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandlingId,
                barnAnnenForelder = barnAnnenForelder,
                behandlingsinformasjonAnnenForelder = emptyList(),
            )
        assertThat(resultat).hasSize(1)
        assertThat(resultat.single().typeId).isEqualTo(identBarn1)
        with(
            resultat
                .single()
                .data.andreForeldre
                .single(),
        ) {
            assertThat(this.ident).isEqualTo(identAnnenForeldre1)
            assertThat(this.harBehandlingUnderArbeid).isFalse()
            assertThat(this.vedtaksperioderBarn).isEmpty()
        }
    }

    @Test
    fun `skal returnere tom liste med vedtaksperioder hvis annen forelder har vedtak men på annet barn`() {
        val barnAnnenForelder =
            mapOf(
                identBarn2 to listOf(identAnnenForeldre1),
            )
        val vedtak = lagVedtak()
        val behandlingsinformasjonAnnenForelder =
            BehandlingsinformasjonAnnenForelder(
                identForelder = identAnnenForeldre1,
                finnesIkkeFerdigstiltBehandling = false,
                iverksattBehandling =
                    BehandlingsinformasjonAnnenForelder.IverksattBehandlingForelder(
                        barnFraTidligereVedtak = mapBarnIdTilIdent,
                        tidligereVedtak = vedtak,
                    ),
            )
        val resultat =
            mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandlingId,
                barnAnnenForelder = barnAnnenForelder,
                behandlingsinformasjonAnnenForelder = listOf(behandlingsinformasjonAnnenForelder),
            )
        assertThat(resultat).hasSize(1)
        assertThat(resultat.single().typeId).isEqualTo(identBarn2)
        with(resultat.single().data) {
            assertThat(this.andreForeldre).hasSize(1)
            assertThat(this.andreForeldre.single().harBehandlingUnderArbeid).isFalse()
            assertThat(this.andreForeldre.single().vedtaksperioderBarn).isEmpty()
        }
    }

    @Test
    fun `skal returnere tom liste med andreForeldre hvis man ikke har andre foreldre`() {
        val barnAnnenForelder =
            mapOf(
                identBarn1 to emptyList<String>(),
            )
        val resultat =
            mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandlingId,
                barnAnnenForelder = barnAnnenForelder,
                behandlingsinformasjonAnnenForelder = emptyList(),
            )
        assertThat(resultat).hasSize(1)
        assertThat(resultat.single().data.andreForeldre).isEmpty()
    }

    private fun lagVedtak(): InnvilgelsePassAvBarn {
        val vedtaksperioder =
            listOf(
                lagVedtaksperiodeGrunnlag(fom = LocalDate.of(2025, 1, 1), tom = LocalDate.of(2025, 1, 1)),
                lagVedtaksperiodeGrunnlag(fom = LocalDate.of(2025, 1, 2), tom = LocalDate.of(2025, 1, 3)),
                lagVedtaksperiodeGrunnlag(fom = LocalDate.of(2025, 1, 3), tom = LocalDate.of(2025, 1, 4)),
            )
        val beregningsgrunnlag =
            beregningsgrunnlag(
                vedtaksperioder = vedtaksperioder,
                utgifter = listOf(UtgiftBarn(barnId = barnId1, 100)),
            )
        val beregningsresultat = beregningsresultatForMåned(grunnlag = beregningsgrunnlag)
        return InnvilgelsePassAvBarn(
            beregningsresultat = BeregningsresultatPassAvBarn(listOf(beregningsresultat)),
            vedtaksperioder = emptyList(),
            beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
        )
    }

    private fun lagVedtakMedSammeBarnMedForskjelligeBarnId(): InnvilgelsePassAvBarn {
        val beregningsgrunnlagBarn1 =
            beregningsgrunnlag(
                vedtaksperioder = listOf(lagVedtaksperiodeGrunnlag(fom = LocalDate.of(2025, 1, 1), tom = LocalDate.of(2025, 1, 1))),
                utgifter = listOf(UtgiftBarn(barnId = barnId1, 100)),
            )
        val beregningsresultatBarn1 = beregningsresultatForMåned(grunnlag = beregningsgrunnlagBarn1)

        val beregningsgrunnlagBarn1GammelId =
            beregningsgrunnlag(
                vedtaksperioder =
                    listOf(
                        lagVedtaksperiodeGrunnlag(fom = LocalDate.of(2025, 1, 2), tom = LocalDate.of(2025, 1, 3)),
                        lagVedtaksperiodeGrunnlag(fom = LocalDate.of(2025, 1, 3), tom = LocalDate.of(2025, 1, 4)),
                    ),
                utgifter = listOf(UtgiftBarn(barnId = barnId1FraTidligereVedtak, 100)),
            )
        val beregningsresultatBarn1GammelId = beregningsresultatForMåned(grunnlag = beregningsgrunnlagBarn1GammelId)
        return InnvilgelsePassAvBarn(
            beregningsresultat = BeregningsresultatPassAvBarn(listOf(beregningsresultatBarn1, beregningsresultatBarn1GammelId)),
            vedtaksperioder = emptyList(),
            beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
        )
    }

    private fun lagVedtaksperiodeGrunnlag(
        fom: LocalDate,
        tom: LocalDate,
    ) = vedtaksperiodeGrunnlag(vedtaksperiodeBeregning(fom = fom, tom = tom))
}
