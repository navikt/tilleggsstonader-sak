package no.nav.tilleggsstonader.sak.statistikk.vedtak.domene

import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.AndelTilkjentYtelse
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.Satstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.util.vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.Beregningsomfang
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatReiseROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.PeriodeMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import java.time.LocalDate

fun lagROAHInnvilgelseMedBeløp(
    reisedato: LocalDate,
    utbetalingsdato: LocalDate,
    beløp: Int,
): Pair<InnvilgelseReiseOppstartAvslutningHjemreise, AndelTilkjentYtelse> {
    val vedtaksperiode = vedtaksperiode(fom = reisedato, tom = reisedato)
    val reise =
        BeregningsresultatReiseROAH(
            reiseId = ReiseId.random(),
            grunnlag =
                BeregningsgrunnlagOffentligTransport(
                    fom = reisedato,
                    tom = reisedato,
                    typeReiseformål = TypeReiseformål.OPPSTART,
                    vedtaksperioder = listOf(vedtaksperiode),
                    utgifter = beløp.toBigDecimal(),
                ),
            beløp = beløp.toBigDecimal(),
        )
    val periode =
        PeriodeMidlertidigBosted(
            globalId = VilkårGlobalId.random(),
            adresseOriginaltBosted = "Opprinnelig bosted",
            adresseMidlertidigBosted = "Midlertidig bosted",
            fom = reisedato,
            tom = reisedato,
            tiltaksvariant = null,
            reiser = listOf(reise),
        )
    val vedtaksdata =
        InnvilgelseReiseOppstartAvslutningHjemreise(
            beregningsresultat = BeregningsresultatROAH(perioder = listOf(periode)),
            vedtaksperioder = listOf(vedtaksperiode),
            beregningsplan = Beregningsplan(Beregningsomfang.ALLE_PERIODER),
        )
    val andelTilkjentYtelse =
        AndelTilkjentYtelse(
            fom = utbetalingsdato,
            tom = utbetalingsdato,
            beløp = beløp,
            satstype = Satstype.DAG,
            type = TypeAndel.REISE_OPPSTART_AAP,
            utbetalingsdato = utbetalingsdato,
            reiseId = reise.reiseId,
        )

    return vedtaksdata to andelTilkjentYtelse
}
