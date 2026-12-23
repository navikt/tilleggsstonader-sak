package no.nav.tilleggsstonader.sak.vedtak.dagligReise

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvisIkke
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.AndelTilkjentYtelse
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.Satstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.util.datoEllerNesteMandagHvisLørdagEllerSøndag
import no.nav.tilleggsstonader.sak.util.iDagHvisMandagEllerForrigeMandag
import no.nav.tilleggsstonader.sak.vedtak.avrundetStønadsbeløp
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatDagligReise
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatPiggdekk
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.RammevedtakPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import java.time.LocalDate

fun BeregningsresultatOffentligTransport.mapTilAndelTilkjentYtelse(saksbehandling: Saksbehandling): List<AndelTilkjentYtelse> =
    reiser
        .flatMap { reise ->
            reise.perioder.map { periode ->
                val målgrupper = periode.grunnlag.vedtaksperioder.map { it.målgruppe }

                brukerfeilHvisIkke(målgrupper.distinct().size == 1) {
                    "Vi støtter foreløpig ikke ulike målgrupper på samme utbetaling. Ta kontakt med utvikler teamet hvis du trenger å gjøre dette."
                }

                lagAndelForDagligReise(
                    saksbehandling = saksbehandling,
                    fomUkedag = periode.grunnlag.fom.datoEllerNesteMandagHvisLørdagEllerSøndag(),
                    beløp = periode.beløp,
                    målgruppe = målgrupper.first(),
                    tiltaksvariant = reise.tiltaksvariant,
                    brukersNavKontor = periode.grunnlag.brukersNavKontor,
                    reiseId = null,
                )
            }
        }.groupBy { Triple(it.type, it.fom, it.brukersNavKontor) }
        .map { (_, andeler) -> andeler.first().copy(beløp = andeler.sumOf { it.beløp }) }

fun BeregningsresultatPrivatBil.mapTilAndelTilkjentYtelse(
    saksbehandling: Saksbehandling,
    rammevedtakPrivatBil: RammevedtakPrivatBil,
): List<AndelTilkjentYtelse> =
    reiser
        .flatMap { reise ->
            val rammevedtakForReise = rammevedtakPrivatBil.hentRammevedtakForReise(reise.reiseId)
            val målgrupper =
                rammevedtakForReise.grunnlag.vedtaksperioder
                    .map { it.målgruppe }
                    .toSet()

            require(målgrupper.size == 1) {
                "Forventer kun én målgruppe, men fikk ${målgrupper.size}: $målgrupper"
            }

            reise.perioder
                .map { periode ->
                    val fom = periode.fom

                    lagAndelForDagligReise(
                        saksbehandling = saksbehandling,
                        fomUkedag = fom.iDagHvisMandagEllerForrigeMandag(),
                        beløp = periode.stønadsbeløp.avrundetStønadsbeløp().toInt(),
                        målgruppe = rammevedtakForReise.finnMålgruppeForReiseperiode(periode),
                        tiltaksvariant = rammevedtakForReise.tiltaksvariant,
                        brukersNavKontor = periode.brukersNavKontor,
                        reiseId = reise.reiseId, // Skal kun opprette andeler for privat-bil med reiseId
                    )
                }
        }.filterNot { it.beløp == 0 }

/**
 * Hver piggdekkavgift utbetales som én andel med hele beløpet, på samme reise som privat bil.
 */
fun BeregningsresultatPiggdekk.mapTilAndelTilkjentYtelse(saksbehandling: Saksbehandling): List<AndelTilkjentYtelse> =
    piggdekkavgifter
        .map { piggdekkavgift ->
            lagAndelForDagligReise(
                saksbehandling = saksbehandling,
                fomUkedag = piggdekkavgift.utbetalingsdato.datoEllerNesteMandagHvisLørdagEllerSøndag(),
                beløp = piggdekkavgift.beløp,
                målgruppe = piggdekkavgift.målgruppe,
                tiltaksvariant = piggdekkavgift.tiltaksvariant,
                brukersNavKontor = piggdekkavgift.brukersNavKontor,
                reiseId = piggdekkavgift.reiseId,
            )
        }.filterNot { it.beløp == 0 }

private fun lagAndelForDagligReise(
    saksbehandling: Saksbehandling,
    fomUkedag: LocalDate,
    beløp: Int,
    målgruppe: FaktiskMålgruppe,
    tiltaksvariant: TypeAktivitet?,
    brukersNavKontor: String?,
    reiseId: ReiseId?,
): AndelTilkjentYtelse {
    val typeAndel =
        when (saksbehandling.stønadstype) {
            Stønadstype.DAGLIG_REISE_TSO -> {
                målgruppe.tilTypeAndel(saksbehandling.stønadstype)
            }

            Stønadstype.DAGLIG_REISE_TSR -> {
                feilHvis(tiltaksvariant == null) {
                    "Tiltaksvariant skal alltid være satt for Daglig reise TSR. Var $tiltaksvariant"
                }
                finnTypeAndelFraTiltaksvariant(tiltaksvariant)
            }

            else -> {
                error("Uforventet stønadstype ${saksbehandling.stønadstype}")
            }
        }

    validerBrukersNavKontorForStønadstype(brukersNavKontor, saksbehandling.stønadstype)

    return AndelTilkjentYtelse(
        beløp = beløp,
        fom = fomUkedag,
        tom = fomUkedag,
        satstype = Satstype.DAG,
        type = typeAndel,
        utbetalingsdato = fomUkedag,
        brukersNavKontor = brukersNavKontor,
        reiseId = reiseId,
    )
}

private fun validerBrukersNavKontorForStønadstype(
    brukersNavKontor: String?,
    stønadstype: Stønadstype,
) {
    when (stønadstype) {
        Stønadstype.DAGLIG_REISE_TSR -> {
            require(!brukersNavKontor.isNullOrBlank()) {
                "Brukers NAV-kontor må være satt for stønadstype $stønadstype"
            }
        }

        Stønadstype.DAGLIG_REISE_TSO -> {
            require(brukersNavKontor == null) {
                "Brukers NAV-kontor skal ikke være satt for stønadstype $stønadstype"
            }
        }

        else -> {}
    }
}

val tiltaksvariantTilTypeAndelMapDagligReiseTsr =
    mapOf(
        TypeAktivitet.ARBFORB to TypeAndel.DAGLIG_REISE_TILTAK_ARBEIDSFORBEREDENDE,
        TypeAktivitet.ARBRRHDAG to TypeAndel.DAGLIG_REISE_TILTAK_ARBEIDSRETTET_REHAB,
        TypeAktivitet.ARBTREN to TypeAndel.DAGLIG_REISE_TILTAK_ARBEIDSTRENING,
        TypeAktivitet.AVKLARAG to TypeAndel.DAGLIG_REISE_TILTAK_AVKLARING,
        TypeAktivitet.DIGIOPPARB to TypeAndel.DAGLIG_REISE_TILTAK_DIGITAL_JOBBKLUBB,
        TypeAktivitet.ENKELAMO to TypeAndel.DAGLIG_REISE_TILTAK_ENKELTPLASS_AMO,
        TypeAktivitet.ENKFAGYRKE to TypeAndel.DAGLIG_REISE_TILTAK_ENKELTPLASS_FAG_YRKE_HOYERE_UTD,
        TypeAktivitet.FORSOPPLEV to TypeAndel.DAGLIG_REISE_TILTAK_FORSØK_OPPLÆRINGSTILTAK_LENGER_VARIGHET,
        TypeAktivitet.GRUPPEAMO to TypeAndel.DAGLIG_REISE_TILTAK_GRUPPE_AMO,
        TypeAktivitet.GRUFAGYRKE to TypeAndel.DAGLIG_REISE_TILTAK_GRUPPE_FAG_YRKE_HOYERE_UTD,
        TypeAktivitet.HOYEREUTD to TypeAndel.DAGLIG_REISE_TILTAK_HØYERE_UTDANNING,
        TypeAktivitet.INDJOBSTOT to TypeAndel.DAGLIG_REISE_TILTAK_INDIVIDUELL_JOBBSTØTTE,
        TypeAktivitet.IPSUNG to TypeAndel.DAGLIG_REISE_TILTAK_INDIVIDUELL_JOBBSTØTTE_UNG,
        TypeAktivitet.JOBBK to TypeAndel.DAGLIG_REISE_TILTAK_JOBBKLUBB,
        TypeAktivitet.INDOPPFAG to TypeAndel.DAGLIG_REISE_TILTAK_OPPFØLGING,
        TypeAktivitet.UTVAOONAV to TypeAndel.DAGLIG_REISE_TILTAK_UTVIDET_OPPFØLGING_I_NAV,
        TypeAktivitet.UTVOPPFOPL to TypeAndel.DAGLIG_REISE_TILTAK_UTVIDET_OPPFØLGING_I_OPPLÆRING,
    )

fun finnTypeAndelFraTiltaksvariant(tiltaksvariant: TypeAktivitet): TypeAndel =
    tiltaksvariantTilTypeAndelMapDagligReiseTsr[tiltaksvariant]
        ?: feil(
            "Tiltaksvariant ${tiltaksvariant.name} (${tiltaksvariant.beskrivelse}) er ikke støttet for " +
                "innvilgelse av daglig reise TSR. Ta kontakt med utviklerteamet.",
        )

fun finnPeriodeFraAndel(
    beregningsresultat: BeregningsresultatDagligReise,
    andelTilkjentYtelse: AndelTilkjentYtelse,
): Datoperiode =
    if (andelTilkjentYtelse.reiseId != null) {
        finnPrivatBilEllerPiggdekkPeriodeFraAndel(beregningsresultat, andelTilkjentYtelse)
    } else {
        finnOffentligTransportPeriodeFraAndel(requireNotNull(beregningsresultat.offentligTransport), andelTilkjentYtelse)
    }

private fun finnOffentligTransportPeriodeFraAndel(
    beregningsresultatOffentligTransport: BeregningsresultatOffentligTransport,
    andelTilkjentYtelse: AndelTilkjentYtelse,
): Datoperiode {
    val reiseperiodeMedSammeDatoSomAndel =
        beregningsresultatOffentligTransport
            .reiser
            .flatMap { it.perioder }
            .filter { it.grunnlag.fom.datoEllerNesteMandagHvisLørdagEllerSøndag() == andelTilkjentYtelse.fom }

    if (reiseperiodeMedSammeDatoSomAndel.isEmpty()) {
        error("Finner ingen reiseperiode fra andel med fom ${andelTilkjentYtelse.fom}")
    }

    return Datoperiode(
        fom = reiseperiodeMedSammeDatoSomAndel.minOf { it.grunnlag.fom },
        tom = reiseperiodeMedSammeDatoSomAndel.maxOf { it.grunnlag.tom },
    )
}

/**
 * Andeler for privat bil og piggdekkavgift har begge reiseId. Hvis de har samme dato, returneres perioden som dekker begge.
 */
private fun finnPrivatBilEllerPiggdekkPeriodeFraAndel(
    beregningsresultat: BeregningsresultatDagligReise,
    andelTilkjentYtelse: AndelTilkjentYtelse,
): Datoperiode {
    val reiseId =
        requireNotNull(andelTilkjentYtelse.reiseId) {
            "Mangler reiseId på andel (fom=${andelTilkjentYtelse.fom})"
        }

    val privatBilPerioder =
        beregningsresultat.privatBil
            ?.reiser
            ?.filter { it.reiseId == reiseId }
            ?.flatMap { it.perioder }
            ?.filter { it.fom.iDagHvisMandagEllerForrigeMandag() == andelTilkjentYtelse.fom }
            ?.map { Datoperiode(it.fom, it.tom) }
            .orEmpty()

    val piggdekkPerioder =
        beregningsresultat.piggdekk
            ?.piggdekkavgifter
            ?.filter {
                it.reiseId == reiseId &&
                    it.utbetalingsdato.datoEllerNesteMandagHvisLørdagEllerSøndag() == andelTilkjentYtelse.fom
            }?.map { Datoperiode(it.fom, it.tom) }
            .orEmpty()

    val perioder = privatBilPerioder + piggdekkPerioder
    if (perioder.isEmpty()) {
        error("Finner ingen periode for privat bil eller piggdekkavgift for reiseId=$reiseId (andelFom=${andelTilkjentYtelse.fom})")
    }

    return Datoperiode(fom = perioder.minOf { it.fom }, tom = perioder.maxOf { it.tom })
}
