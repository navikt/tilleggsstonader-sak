package no.nav.tilleggsstonader.sak.vedtak.dagligReise.beregning.piggdekk

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.utils.dato.desember
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.Satstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.util.RammevedtakPrivatBilUtil.rammevedtakPrivatBil
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.faktaPrivatBil
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vedtaksperiode
import no.nav.tilleggsstonader.sak.util.vilkårDagligReise
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatDagligReise
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatPiggdekk
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.RammevedtakPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.finnPeriodeFraAndel
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.mapTilAndelTilkjentYtelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.VilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDelperiodePrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.math.BigDecimal
import java.time.LocalDate

class PiggdekkBeregningTest {
    private val reiseId = ReiseId.random()
    private val behandlingId = BehandlingId.random()
    private val privatBilVilkår =
        vilkårDagligReise(
            behandlingId = behandlingId,
            fom = 1 januar 2025,
            tom = 31 mars 2025,
            fakta =
                faktaPrivatBil(
                    reiseId = reiseId,
                    reiseperioder =
                        listOf(
                            FaktaDelperiodePrivatBil(
                                fom = 1 januar 2025,
                                tom = 31 mars 2025,
                                reisedagerPerUke = 5,
                                bompengerPerDag = null,
                                fergekostnadPerDag = null,
                                skalBehandlesManuelt = false,
                                begrunnelseManuellBehandling = "",
                            ),
                        ),
                ),
        )
    private val rammevedtak =
        rammevedtakPrivatBil(
            reiseId = reiseId,
            fom = 1 januar 2025,
            tom = 31 mars 2025,
            vedtaksperioder = listOf(vedtaksperiode(fom = 1 januar 2025, tom = 31 mars 2025)),
        )

    // Onsdag
    private val dagensDato = 15 januar 2025

    @ParameterizedTest
    @EnumSource(TypeOblat::class)
    fun `hele beløpet utbetales én gang uavhengig av type oblat`(typeOblat: TypeOblat) {
        val resultat = beregn(listOf(piggdekkvilkår(typeOblat = typeOblat, beløp = 1200)))

        with(resultat!!.piggdekkavgifter.single()) {
            assertThat(beløp).isEqualTo(1200)
            assertThat(this.typeOblat).isEqualTo(typeOblat)
            assertThat(utbetalingsdato).isEqualTo(dagensDato)
            assertThat(this.reiseId).isEqualTo(reiseId)
            assertThat(fraTidligereVedtak).isFalse()
        }
    }

    @Test
    fun `utbetales første mandag når beregning skjer i helg`() {
        val resultat = beregn(listOf(piggdekkvilkår()), dagensDato = 18 januar 2025)

        assertThat(resultat!!.piggdekkavgifter.single().utbetalingsdato).isEqualTo(20 januar 2025)
    }

    @Test
    fun `utbetales så snart som mulig selv om vilkåret starter fram i tid`() {
        val resultat = beregn(listOf(piggdekkvilkår(fom = 17 januar 2025, tom = 31 mars 2025)))

        assertThat(resultat!!.piggdekkavgifter.single().utbetalingsdato).isEqualTo(dagensDato)
    }

    @Test
    fun `hvert oppfylte vilkår gir en egen utbetaling, også på samme reise`() {
        val resultat =
            beregn(
                listOf(
                    piggdekkvilkår(fom = 1 januar 2025, tom = 31 januar 2025, beløp = 500),
                    piggdekkvilkår(fom = 1 februar 2025, tom = 28 februar 2025, beløp = 700),
                ),
            )

        assertThat(resultat!!.piggdekkavgifter.map { it.beløp }).containsExactlyInAnyOrder(500, 700)
    }

    @Test
    fun `vilkår som ikke er oppfylt gir ingen utbetaling`() {
        val resultat = beregn(listOf(piggdekkvilkår(resultat = Vilkårsresultat.IKKE_OPPFYLT)))

        assertThat(resultat).isNull()
    }

    @Test
    fun `uendret beløp fra forrige vedtak beholder utbetalingsdato`() {
        val vilkår = piggdekkvilkår(beløp = 1000)
        val forrige = beregn(listOf(vilkår), dagensDato = 6 januar 2025)

        val resultat = beregn(listOf(vilkår.copy(tom = 28 februar 2025)), forrige = forrige, dagensDato = 3 mars 2025)

        with(resultat!!.piggdekkavgifter.single()) {
            assertThat(utbetalingsdato).isEqualTo(6 januar 2025)
            assertThat(tom).isEqualTo(28 februar 2025)
            assertThat(fraTidligereVedtak).isTrue()
        }
    }

    @Test
    fun `endret beløp utbetales på nytt med ny dato`() {
        val vilkår = piggdekkvilkår(beløp = 1000)
        val forrige = beregn(listOf(vilkår), dagensDato = 6 januar 2025)
        val endretVilkår = vilkår.copy(fakta = vilkår.fakta!!.copy(beløp = BigDecimal(1500)))

        val resultat = beregn(listOf(endretVilkår), forrige = forrige, dagensDato = 3 mars 2025)

        with(resultat!!.piggdekkavgifter.single()) {
            assertThat(beløp).isEqualTo(1500)
            assertThat(utbetalingsdato).isEqualTo(3 mars 2025)
            assertThat(fraTidligereVedtak).isFalse()
        }
    }

    @Test
    fun `fjernet vilkår gir ingen piggdekkavgift i nytt resultat`() {
        val forrige = beregn(listOf(piggdekkvilkår()), dagensDato = 6 januar 2025)

        assertThat(beregn(emptyList(), forrige = forrige)).isNull()
    }

    @Test
    fun `beløp med øre gir feil`() {
        assertThrows<ApiFeil> {
            beregn(listOf(piggdekkvilkår(beløp = BigDecimal("100.50"))))
        }
    }

    @Test
    fun `privat bil-reise uten rammevedtak gir feil`() {
        assertThrows<ApiFeil> {
            beregn(listOf(piggdekkvilkår()), rammevedtak = null)
        }
    }

    @Test
    fun `andel får hele beløpet på utbetalingsdato og kobles til reisen`() {
        val resultat = beregn(listOf(piggdekkvilkår(beløp = 1200)))!!

        val andel = resultat.mapTilAndelTilkjentYtelse(saksbehandling(fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))).single()

        assertThat(andel.beløp).isEqualTo(1200)
        assertThat(andel.fom).isEqualTo(dagensDato)
        assertThat(andel.tom).isEqualTo(dagensDato)
        assertThat(andel.utbetalingsdato).isEqualTo(dagensDato)
        assertThat(andel.satstype).isEqualTo(Satstype.DAG)
        assertThat(andel.type).isEqualTo(TypeAndel.DAGLIG_REISE_AAP)
        assertThat(andel.reiseId).isEqualTo(reiseId)
    }

    @Test
    fun `finnPeriodeFraAndel finner perioden til piggdekkvilkåret`() {
        val resultat = beregn(listOf(piggdekkvilkår(fom = 1 januar 2025, tom = 31 desember 2025)))!!
        val andel = resultat.mapTilAndelTilkjentYtelse(saksbehandling(fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO))).single()

        val periode =
            finnPeriodeFraAndel(
                BeregningsresultatDagligReise(offentligTransport = null, privatBil = null, piggdekk = resultat),
                andel,
            )

        assertThat(periode.fom).isEqualTo(1 januar 2025)
        assertThat(periode.tom).isEqualTo(31 desember 2025)
    }

    private fun beregn(
        piggdekkvilkår: List<VilkårDagligReisePiggdekk>,
        forrige: BeregningsresultatPiggdekk? = null,
        rammevedtak: RammevedtakPrivatBil? = this.rammevedtak,
        dagensDato: LocalDate = this.dagensDato,
    ) = PiggdekkBeregning.beregn(
        piggdekkvilkår = piggdekkvilkår,
        oppfylteVilkårDagligReise = listOf(privatBilVilkår),
        rammevedtakPrivatBil = rammevedtak,
        forrigeBeregningsresultat = forrige,
        stønadstype = Stønadstype.DAGLIG_REISE_TSO,
        brukersNavKontor = null,
        dagensDato = dagensDato,
    )

    private fun piggdekkvilkår(
        fom: LocalDate = 1 januar 2025,
        tom: LocalDate = 31 mars 2025,
        typeOblat: TypeOblat = TypeOblat.SESONGOBLAT,
        beløp: Int = 1000,
        resultat: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
    ) = piggdekkvilkår(fom, tom, typeOblat, BigDecimal(beløp), resultat)

    private fun piggdekkvilkår(
        fom: LocalDate = 1 januar 2025,
        tom: LocalDate = 31 mars 2025,
        typeOblat: TypeOblat = TypeOblat.SESONGOBLAT,
        beløp: BigDecimal,
        resultat: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
    ) = VilkårDagligReisePiggdekk(
        globalId = VilkårGlobalId.random(),
        behandlingId = behandlingId,
        fom = fom,
        tom = tom,
        resultat = resultat,
        status = null,
        delvilkårsett = emptyList(),
        fakta =
            if (resultat == Vilkårsresultat.OPPFYLT) {
                FaktaDagligReisePiggdekk(vurderingBilligsteOblat = "vurdering", typeOblat = typeOblat, beløp = beløp)
            } else {
                null
            },
        privatBilVilkårGlobalId = privatBilVilkår.globalId!!,
    )
}
