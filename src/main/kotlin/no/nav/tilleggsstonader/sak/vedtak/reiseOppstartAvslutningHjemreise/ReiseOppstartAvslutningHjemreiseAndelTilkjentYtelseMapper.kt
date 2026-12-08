package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.libs.feil.feilHvisIkke
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.AndelTilkjentYtelse
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.Satstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.util.datoEllerNesteMandagHvisLørdagEllerSøndag
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.PeriodeMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperiode
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

fun PeriodeMidlertidigBosted.mapTilAndelerTilkjentYtelse(
    saksbehandling: Saksbehandling,
    vedtaksperioder: List<Vedtaksperiode>,
    paraplyvilkår: List<VilkårMidlertidigBosted>,
    aktiviteter: List<Vilkårperiode>,
): List<AndelTilkjentYtelse> {
    val tiltaksvariant =
        finnTiltaksvariant(
            stønadstype = saksbehandling.stønadstype,
            globalId = globalId,
            paraplyvilkår = paraplyvilkår,
            aktiviteter = aktiviteter,
        )

    return this.reiser.map { reise ->
        lagAndelForROAH(
            saksbehandling = saksbehandling,
            reiseFom = reise.grunnlag.fom,
            beløp = reise.beløp,
            reiseId = reise.reiseId,
            vedtaksperioder = vedtaksperioder,
            tiltaksvariant = tiltaksvariant,
        )
    }
}

private fun lagAndelForROAH(
    saksbehandling: Saksbehandling,
    reiseFom: LocalDate,
    beløp: BigDecimal,
    reiseId: ReiseId,
    vedtaksperioder: List<Vedtaksperiode>,
    tiltaksvariant: TypeAktivitet?,
): AndelTilkjentYtelse {
    // Reisen kan vare lenger enn én dag, men utbetales som en dagsats med reisens startdato som betalingsdag.
    val fomUkedag = reiseFom.datoEllerNesteMandagHvisLørdagEllerSøndag()

    val typeAndel =
        finnTypeAndelReiseOppstart(
            saksbehandling = saksbehandling,
            reiseDato = reiseFom,
            vedtaksperioder = vedtaksperioder,
            tiltaksvariant = tiltaksvariant,
        )

    return AndelTilkjentYtelse(
        beløp = beløp.setScale(0, RoundingMode.HALF_UP).toInt(),
        fom = fomUkedag,
        tom = fomUkedag,
        satstype = Satstype.DAG,
        type = typeAndel,
        utbetalingsdato = fomUkedag,
        reiseId = reiseId,
    )
}

private fun finnTypeAndelReiseOppstart(
    saksbehandling: Saksbehandling,
    reiseDato: LocalDate,
    vedtaksperioder: List<Vedtaksperiode>,
    tiltaksvariant: TypeAktivitet?,
): TypeAndel =
    when (saksbehandling.stønadstype) {
        Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO -> {
            val målgrupper =
                vedtaksperioder
                    .filter { !reiseDato.isBefore(it.fom) && !reiseDato.isAfter(it.tom) }
                    .map { it.målgruppe }
                    .distinct()

            feilHvisIkke(målgrupper.size == 1) {
                "Forventer nøyaktig én målgruppe for reisedato $reiseDato, fant $målgrupper"
            }
            målgrupper.single().tilTypeAndel(saksbehandling.stønadstype)
        }

        Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR -> {
            feilHvis(tiltaksvariant == null) {
                "Forventer at tiltaksvariant skal være satt ved opprettelse av andeler for tiltakshenten"
            }

            finnTypeAndelFraTiltaksvariantReiseOppstart(tiltaksvariant)
        }

        else -> feil("Uforventet stønadstype ${saksbehandling.stønadstype} for reise oppstart/avslutning/hjemreise")
    }

/**
 * Finner tilhørende tiltaksvariant dersom reisen gjelder TSR/tiltaksenheten
 * Returnerer null dersom det gjelder TSO/NAY
 */
private fun finnTiltaksvariant(
    stønadstype: Stønadstype,
    globalId: VilkårGlobalId,
    paraplyvilkår: List<VilkårMidlertidigBosted>,
    aktiviteter: List<Vilkårperiode>,
): TypeAktivitet? {
    if (stønadstype === Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO) {
        return null
    }

    val tilhørendeVilkår =
        paraplyvilkår.find { it.globalId == globalId } ?: feil("Fant ingen vilkår med globalId=$globalId")
    val tilhørendeAktivitet =
        aktiviteter.find { it.globalId == tilhørendeVilkår.aktivitetId }
            ?: feil("Det finnes ingen aktivitet som er knyttet til reisen. AktivitetId=${tilhørendeVilkår.aktivitetId}")

    val tiltaksvariant =
        tilhørendeAktivitet.tiltaksvariant
            ?: feil("Aktivitet knyttet til reise mangler tiltaksvariant. Det må settes for å kunne utbetale stønad.")

    return tiltaksvariant
}

val tiltaksvariantTilTypeAndelReiseOppstartMap =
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

fun finnTypeAndelFraTiltaksvariantReiseOppstart(tiltaksvariant: TypeAktivitet): TypeAndel =
    tiltaksvariantTilTypeAndelReiseOppstartMap[tiltaksvariant]
        ?: feil(
            "Tiltaksvariant ${tiltaksvariant.name} (${tiltaksvariant.beskrivelse}) er ikke støttet for " +
                "innvilgelse av reise oppstart/avslutning/hjemreise TSR. Ta kontakt med utviklerteamet.",
        )
