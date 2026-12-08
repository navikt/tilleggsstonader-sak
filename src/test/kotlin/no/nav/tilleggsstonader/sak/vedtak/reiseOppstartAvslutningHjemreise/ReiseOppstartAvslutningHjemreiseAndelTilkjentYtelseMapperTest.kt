package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.test.assertions.catchThrowableOfType
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.Satstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatReiseROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.PeriodeMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.NødvendigUtgift
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.GeneriskVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.AktivitetFaktaOgVurdering
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class ReiseOppstartAvslutningHjemreiseAndelTilkjentYtelseMapperTest {
    @Test
    fun `mapper alle tiltaksvarianter for TSR til riktig TypeAndel`() {
        val forventet =
            mapOf(
                TypeAktivitet.ARBFORB to TypeAndel.REISE_OPPSTART_TILTAK_ARBEIDSFORBEREDENDE,
                TypeAktivitet.ARBTREN to TypeAndel.REISE_OPPSTART_TILTAK_ARBEIDSTRENING,
                TypeAktivitet.AVKLARAG to TypeAndel.REISE_OPPSTART_TILTAK_AVKLARING,
                TypeAktivitet.ENKELAMO to TypeAndel.REISE_OPPSTART_TILTAK_ENKELTPLASS_AMO,
                TypeAktivitet.ENKFAGYRKE to TypeAndel.REISE_OPPSTART_TILTAK_ENKELTPLASS_FAG_YRKE_HOYERE_UTD,
                TypeAktivitet.GRUPPEAMO to TypeAndel.REISE_OPPSTART_TILTAK_GRUPPE_AMO,
                TypeAktivitet.GRUFAGYRKE to TypeAndel.REISE_OPPSTART_TILTAK_GRUPPE_FAG_YRKE_HOYERE_UTD,
                TypeAktivitet.HOYEREUTD to TypeAndel.REISE_OPPSTART_TILTAK_HØYERE_UTDANNING,
                TypeAktivitet.JOBBK to TypeAndel.REISE_OPPSTART_TILTAK_JOBBKLUBB,
                TypeAktivitet.INDOPPFAG to TypeAndel.REISE_OPPSTART_TILTAK_OPPFØLGING,
            )

        forventet.forEach { (tiltaksvariant, typeAndel) ->
            assertThat(finnTypeAndelFraTiltaksvariantReiseOppstart(tiltaksvariant)).isEqualTo(typeAndel)
        }
    }

    @Test
    fun `kaster feil for tiltaksvariant som ikke er en del av reise oppstart sitt reduserte tiltakssett`() {
        val feil =
            catchThrowableOfType<Feil> {
                finnTypeAndelFraTiltaksvariantReiseOppstart(TypeAktivitet.UTVOPPFOPL)
            }
        assertThat(feil.message).contains("Ta kontakt med utviklerteamet")
    }

    @Test
    fun `mapper offentlig transport for TSO til riktig TypeAndel basert på målgruppe i overlappende vedtaksperiode`() {
        val reisedato = 5 januar 2026 // mandag
        val saksbehandling =
            saksbehandling(
                fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO),
            )
        val vedtaksperioder =
            listOf(
                vedtaksperiode(
                    fom = 1 januar 2026,
                    tom = 31 januar 2026,
                    målgruppe = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
                ),
            )

        val beregningsresultat =
            periodeMidlertidigBostedMedReise(
                fom = reisedato,
                reiser =
                    listOf(
                        beregningsresultatOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            utgift = 40.toBigDecimal(),
                            fom = reisedato,
                        ),
                    ),
            )

        val andeler =
            beregningsresultat.mapTilAndelerTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = vedtaksperioder,
                paraplyvilkår = emptyList(),
                aktiviteter = emptyList(),
            )

        assertThat(andeler).hasSize(1)

        with(andeler[0]) {
            assertThat(type).isEqualTo(TypeAndel.REISE_OPPSTART_AAP)
            assertThat(satstype).isEqualTo(Satstype.DAG)
            assertThat(fom).isEqualTo(reisedato)
            assertThat(tom).isEqualTo(reisedato)
            assertThat(beløp).isEqualTo(40)
        }
    }

    @Test
    fun `flytter reisedato som havner på en lørdag til påfølgende mandag`() {
        val lørdag = 3 januar 2026
        val mandag = 5 januar 2026
        val saksbehandling =
            saksbehandling(
                fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO),
            )
        val vedtaksperioder =
            listOf(
                vedtaksperiode(
                    fom = 1 januar 2026,
                    tom = 31 januar 2026,
                    målgruppe = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
                ),
            )
        val beregningsresultat =
            periodeMidlertidigBostedMedReise(
                fom = lørdag,
                reiser =
                    listOf(
                        beregningsresultatOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            utgift = 40.toBigDecimal(),
                            fom = lørdag,
                        ),
                    ),
            )

        val andeler =
            beregningsresultat.mapTilAndelerTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = vedtaksperioder,
                paraplyvilkår = emptyList(),
                aktiviteter = emptyList(),
            )
        assertThat(andeler).hasSize(1)

        with(andeler[0]) {
            assertThat(fom).isEqualTo(mandag)
            assertThat(tom).isEqualTo(mandag)
            assertThat(utbetalingsdato).isEqualTo(mandag)
        }
    }

    @Test
    fun `reise som strekker seg over flere dager utbetales som en dagsats på reisens startdato`() {
        val startdato = 5 januar 2026 // mandag
        val sluttdato = 9 januar 2026
        val saksbehandling =
            saksbehandling(
                fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO),
            )
        val vedtaksperioder =
            listOf(
                vedtaksperiode(
                    fom = 1 januar 2026,
                    tom = 31 januar 2026,
                    målgruppe = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
                ),
            )
        val beregningsresultat =
            periodeMidlertidigBostedMedReise(
                fom = startdato,
                tom = sluttdato,
                reiser =
                    listOf(
                        beregningsresultatOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            utgift = 40.toBigDecimal(),
                            fom = startdato,
                            tom = sluttdato,
                        ),
                    ),
            )

        val andeler =
            beregningsresultat.mapTilAndelerTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = vedtaksperioder,
                paraplyvilkår = emptyList(),
                aktiviteter = emptyList(),
            )

        assertThat(andeler).hasSize(1)
        with(andeler[0]) {
            assertThat(fom).isEqualTo(startdato)
            assertThat(tom).isEqualTo(startdato)
            assertThat(beløp).isEqualTo(40)
        }
    }

    @Test
    fun `mapper offentlig transport for TSR til riktig TypeAndel basert på tiltaksvariant på aktiviteten`() {
        val reisedato = 5 januar 2026 // mandag
        val aktivitet =
            VilkårperiodeTestUtil.aktivitet(tiltaksvariant = TypeAktivitet.GRUPPEAMO)
        val globalId = VilkårGlobalId.random()
        val paraplyvilkår = vilkårMidlertidigBostedMedReise(globalId = globalId, fom = reisedato, aktivitet = aktivitet)

        val saksbehandling =
            saksbehandling(
                fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR),
            )
        val beregningsresultat =
            periodeMidlertidigBostedMedReise(
                globalId = globalId,
                fom = reisedato,
                reiser =
                    listOf(
                        beregningsresultatOffentligTransport(
                            reiseId = dummyReiseId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            utgift = 40.toBigDecimal(),
                            fom = reisedato,
                        ),
                    ),
            )

        val andeler =
            beregningsresultat.mapTilAndelerTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = emptyList(),
                paraplyvilkår = listOf(paraplyvilkår),
                aktiviteter = listOf(aktivitet),
            )

        assertThat(andeler).hasSize(1)
        assertThat(andeler[0].type).isEqualTo(TypeAndel.REISE_OPPSTART_TILTAK_GRUPPE_AMO)
    }

    private fun vilkårMidlertidigBostedMedReise(
        globalId: VilkårGlobalId = VilkårGlobalId.random(),
        aktivitet: GeneriskVilkårperiode<AktivitetFaktaOgVurdering>,
        fom: LocalDate,
        tom: LocalDate = fom,
    ) = VilkårMidlertidigBosted(
        globalId = globalId,
        behandlingId = aktivitet.behandlingId,
        aktivitetId = aktivitet.globalId,
        fom = fom,
        tom = tom,
        resultat = Vilkårsresultat.OPPFYLT,
        status = VilkårStatus.NY,
        delvilkårsett = emptyList(),
        fakta =
            FaktaMidlertidigBosted(
                fraAdresse = "Adresse fra",
                tilAdresse = "Adresse til",
                antallHjemreiserOrdinærKvote = 4,
                begrunnelseAntallHjemreiser = "Begrunnelse",
            ),
        reiser =
            listOf(
                vilkårReise(
                    fom = fom,
                    tom = tom,
                ),
            ),
    )

    private fun vilkårReise(
        fom: LocalDate,
        tom: LocalDate = fom,
    ) = VilkårReise(
        reiseId = dummyReiseId,
        fom = fom,
        tom = tom,
        egenVurdering = Vilkårsresultat.OPPFYLT,
        status = VilkårStatus.NY,
        delvilkårsett = emptyList(),
        fakta =
            FaktaOffentligTransport(
                TypeReiseformål.OPPSTART,
                nødvendigUtgift = NødvendigUtgift(erUtgiftenNødvendig = SvarJaNei.JA, begrunnelse = null),
                utgifterOffentligTransport = 100.toBigDecimal(),
                begrunnelse = "Begrunnelse",
            ),
        paraplyvilkåretsResultat = Vilkårsresultat.OPPFYLT,
    )

    private fun periodeMidlertidigBostedMedReise(
        globalId: VilkårGlobalId = VilkårGlobalId.random(),
        fom: LocalDate,
        tom: LocalDate = fom,
        reiser: List<BeregningsresultatReiseROAH>,
    ) = PeriodeMidlertidigBosted(
        globalId = globalId,
        adresseOriginaltBosted = "adresse",
        adresseMidlertidigBosted = "adresse",
        fom = fom,
        tom = tom,
        reiser = reiser,
    )

    private fun beregningsresultatOffentligTransport(
        reiseId: ReiseId,
        typeReiseformål: TypeReiseformål = TypeReiseformål.OPPSTART,
        utgift: BigDecimal = 40.toBigDecimal(),
        fom: LocalDate,
        tom: LocalDate = fom,
    ) = BeregningsresultatReiseROAH(
        reiseId = reiseId,
        grunnlag =
            BeregningsgrunnlagOffentligTransport(
                typeReiseformål = typeReiseformål,
                utgifter = utgift,
                fom = fom,
                tom = tom,
                vedtaksperioder = emptyList(),
            ),
        beløp = utgift,
    )
}
