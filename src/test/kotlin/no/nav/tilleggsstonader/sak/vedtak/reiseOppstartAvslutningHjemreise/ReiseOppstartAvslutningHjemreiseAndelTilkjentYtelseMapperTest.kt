package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.test.assertions.catchThrowableOfType
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.Satstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatReiseROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.NødvendigUtgift
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.GeneriskVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.AktivitetFaktaOgVurdering
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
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
            BeregningsresultatReiseROAH(
                reiseId = dummyReiseId,
                grunnlag =
                    BeregningsgrunnlagOffentligTransport(
                        typeReiseformål = TypeReiseformål.OPPSTART,
                        utgifter = 40.toBigDecimal(),
                        fom = reisedato,
                        tom = reisedato,
                        vedtaksperioder = emptyList(),
                    ),
                beløp = 40.toBigDecimal(),
            )

        val andel =
            beregningsresultat.mapTilAndelTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = vedtaksperioder,
                reisevilkår = emptyList(),
                aktiviteter = emptyList(),
            )

        assertThat(andel.type).isEqualTo(TypeAndel.REISE_OPPSTART_AAP)
        assertThat(andel.satstype).isEqualTo(Satstype.DAG)
        assertThat(andel.fom).isEqualTo(reisedato)
        assertThat(andel.tom).isEqualTo(reisedato)
        assertThat(andel.beløp).isEqualTo(40)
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
            BeregningsresultatReiseROAH(
                reiseId = dummyReiseId,
                grunnlag =
                    BeregningsgrunnlagOffentligTransport(
                        typeReiseformål = TypeReiseformål.OPPSTART,
                        utgifter = 40.toBigDecimal(),
                        fom = lørdag,
                        tom = lørdag,
                        vedtaksperioder = emptyList(),
                    ),
                beløp = 40.toBigDecimal(),
            )

        val andel =
            beregningsresultat.mapTilAndelTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = vedtaksperioder,
                reisevilkår = emptyList(),
                aktiviteter = emptyList(),
            )

        assertThat(andel.fom).isEqualTo(mandag)
        assertThat(andel.tom).isEqualTo(mandag)
        assertThat(andel.utbetalingsdato).isEqualTo(mandag)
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
            BeregningsresultatReiseROAH(
                reiseId = dummyReiseId,
                grunnlag =
                    BeregningsgrunnlagOffentligTransport(
                        typeReiseformål = TypeReiseformål.OPPSTART,
                        utgifter = 40.toBigDecimal(),
                        fom = startdato,
                        tom = sluttdato,
                        vedtaksperioder = emptyList(),
                    ),
                beløp = 40.toBigDecimal(),
            )

        val andel =
            beregningsresultat.mapTilAndelTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = vedtaksperioder,
                reisevilkår = emptyList(),
                aktiviteter = emptyList(),
            )

        assertThat(andel.fom).isEqualTo(startdato)
        assertThat(andel.tom).isEqualTo(startdato)
        assertThat(andel.beløp).isEqualTo(40)
    }

    @Test
    fun `mapper offentlig transport for TSR til riktig TypeAndel basert på tiltaksvariant på aktiviteten`() {
        val reisedato = 5 januar 2026 // mandag
        val aktivitet =
            VilkårperiodeTestUtil.aktivitet(tiltaksvariant = TypeAktivitet.GRUPPEAMO)
        val vilkårReise = vilkårReise(reisedato, aktivitet)

        val saksbehandling =
            saksbehandling(
                fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR),
            )
        val beregningsresultat =
            BeregningsresultatReiseROAH(
                reiseId = dummyReiseId,
                grunnlag =
                    BeregningsgrunnlagOffentligTransport(
                        typeReiseformål = TypeReiseformål.OPPSTART,
                        utgifter = 40.toBigDecimal(),
                        fom = reisedato,
                        tom = reisedato,
                        vedtaksperioder = emptyList(),
                    ),
                beløp = 40.toBigDecimal(),
            )

        val andel =
            beregningsresultat.mapTilAndelTilkjentYtelse(
                saksbehandling = saksbehandling,
                vedtaksperioder = emptyList(),
                reisevilkår = listOf(vilkårReise),
                aktiviteter = listOf(aktivitet),
            )

        assertThat(andel.type).isEqualTo(TypeAndel.REISE_OPPSTART_TILTAK_GRUPPE_AMO)
    }

    private fun vilkårReise(reisedato: LocalDate, aktivitet: GeneriskVilkårperiode<AktivitetFaktaOgVurdering>) =
        VilkårReise(
            id = VilkårId.random(),
            globalId = VilkårGlobalId.random(),
            behandlingId = aktivitet.behandlingId,
            aktivitetId = aktivitet.globalId,
            reiseId = dummyReiseId,
            fom = reisedato,
            tom = reisedato,
            resultat = Vilkårsresultat.OPPFYLT,
            status = VilkårStatus.NY,
            delvilkårsett = emptyList(),
            fakta = FaktaOffentligTransport(
                TypeReiseformål.OPPSTART,
                nødvendigUtgift = NødvendigUtgift(erUtgiftenNødvendig = SvarJaNei.JA, begrunnelse = null),
                utgifterOffentligTransport = 100.toBigDecimal(),
                begrunnelse = "Begrunnelse",
            ),
            parentVilkår = VilkårGlobalId.random(),
        )
}
