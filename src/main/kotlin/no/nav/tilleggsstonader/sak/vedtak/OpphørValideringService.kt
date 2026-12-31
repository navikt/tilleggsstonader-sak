package no.nav.tilleggsstonader.sak.vedtak

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.tidligsteendring.UtledTidligsteEndringService
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.AndelTilkjentYtelse
import no.nav.tilleggsstonader.sak.util.norskFormat
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.domain.BeregningsresultatPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.domain.BeregningsresultatReiseTilSamling
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperioder
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.felles.Vilkårstatus
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.YearMonth

@Service
class OpphørValideringService(
    private val vilkårsperiodeService: VilkårperiodeService,
    private val vilkårService: VilkårService,
    private val utledTidligsteEndringService: UtledTidligsteEndringService,
) {
    fun validerVilkårperioder(
        saksbehandling: Saksbehandling,
        opphørsdato: LocalDate,
    ) {
        val vilkår = vilkårService.hentVilkår(saksbehandling.id)
        val vilkårperioder = vilkårsperiodeService.hentVilkårperioder(saksbehandling.id)

        validerIngenNyeOppfylteVilkårEllerVilkårperioder(vilkår, vilkårperioder)
        validerIngenEndredePerioderMedTomEtterOpphørsdato(
            vilkårperioder,
            vilkår,
            opphørsdato,
        )
        validerIngenEndringerIVilkårEllerVilkårperioderFørOpphørsdato(
            behandlingId = saksbehandling.id,
            opphørsdato = opphørsdato,
        )
    }

    fun validerIngenUtbetalingEtterOpphørsdato(
        beregningsresultatPassAvBarn: BeregningsresultatPassAvBarn,
        opphørsdato: LocalDate,
    ) {
        beregningsresultatPassAvBarn.perioder.forEach { periode ->
            periode.beløpsperioder
                .filter { it.beløp > 0 }
                .forEach {
                    brukerfeilHvis(
                        it.dato >= opphørsdato,
                    ) { "Opphør er et ugyldig vedtaksresultat fordi det er utbetalinger på eller etter opphørsdato" }
                }
        }
    }

    fun validerIngenUtbetalingEtterOpphørsdatoDagligReise(
        beregningsresultatDagligReise: BeregningsresultatDagligReise,
        opphørsdato: LocalDate,
    ) {
        beregningsresultatDagligReise.offentligTransport?.reiser?.forEach { reise ->
            reise.perioder
                .filter { it.beløp > 0 }
                .forEach {
                    brukerfeilHvis(
                        it.grunnlag.fom >= opphørsdato,
                    ) { "Opphør er et ugyldig vedtaksresultat fordi det er utbetalinger på eller etter opphørsdato" }
                }
        }
        beregningsresultatDagligReise.piggdekk?.piggdekkavgifter?.forEach {
            brukerfeilHvis(
                it.fom >= opphørsdato,
            ) {
                "Opphør er et ugyldig vedtaksresultat fordi det er piggdekkavgift på eller etter opphørsdato. Endre perioden eller slett piggdekkvilkåret."
            }
        }
    }

    fun validerIngenUtbetalingEtterOpphørsdatoReiseTilSamling(
        beregningsresultatReiseTilSamling: BeregningsresultatReiseTilSamling,
        opphørsdato: LocalDate,
    ) {
        beregningsresultatReiseTilSamling.offentligTransport
            .filter { it.beløp > 0.toBigDecimal() }
            .forEach {
                brukerfeilHvis(
                    it.grunnlag.fom >= opphørsdato,
                ) { "Opphør er et ugyldig vedtaksresultat fordi det er utbetalinger på eller etter opphørsdato" }
            }
        beregningsresultatReiseTilSamling.privatBil
            .filter { it.beløp > 0.toBigDecimal() }
            .forEach {
                brukerfeilHvis(
                    it.grunnlag.fom >= opphørsdato,
                ) { "Opphør er et ugyldig vedtaksresultat fordi det er utbetalinger på eller etter opphørsdato" }
            }
        beregningsresultatReiseTilSamling.drosje
            .filter { it.beløp > 0.toBigDecimal() }
            .forEach {
                brukerfeilHvis(
                    it.grunnlag.fom >= opphørsdato,
                ) { "Opphør er et ugyldig vedtaksresultat fordi det er utbetalinger på eller etter opphørsdato" }
            }
    }

    fun validerIngenUtbetalingEtterOpphørsdatoFlytting(
        andeler: List<AndelTilkjentYtelse>,
        opphørsdato: LocalDate,
    ) {
        andeler
            .filter { it.beløp > 0 }
            .forEach {
                brukerfeilHvis(it.utbetalingsdato >= opphørsdato) {
                    "Opphør er et ugyldig vedtaksresultat fordi det er utbetalinger på eller etter opphørsdato"
                }
            }
    }

    fun validerVedtaksperioderAvkortetVedOpphør(
        forrigeBehandlingsVedtaksperioder: List<Vedtaksperiode>,
        opphørsdato: LocalDate,
    ) {
        val senesteTomIForrigeVedtaksperioder = forrigeBehandlingsVedtaksperioder.maxOf { it.tom }

        brukerfeilHvis(senesteTomIForrigeVedtaksperioder < opphørsdato) {
            "Opphør er et ugyldig valg fordi ønsket opphørsdato ikke korter ned vedtaket."
        }
    }

    private fun validerIngenEndringerIVilkårEllerVilkårperioderFørOpphørsdato(
        behandlingId: BehandlingId,
        opphørsdato: LocalDate,
    ) {
        val tidligsteEndring =
            utledTidligsteEndringService.utledTidligsteEndringIgnorerVedtaksperioder(
                behandlingId = behandlingId,
            )

        brukerfeilHvis(tidligsteEndring != null && tidligsteEndring < opphørsdato) {
            "Opphør er et ugyldig vedtaksresultat fordi opphørsdato (${opphørsdato.norskFormat()}) er etter tidligste endring (${tidligsteEndring?.norskFormat()})"
        }
    }

    private fun validerIngenNyeOppfylteVilkårEllerVilkårperioder(
        vilkår: List<Vilkår>,
        vilkårperioder: Vilkårperioder,
    ) {
        brukerfeilHvis(vilkår.any { it.status == VilkårStatus.NY && it.resultat == Vilkårsresultat.OPPFYLT }) {
            "Opphør er et ugyldig vedtaksresultat fordi det er lagt inn nye utgifter med oppfylte vilkår"
        }
        brukerfeilHvis(vilkårperioder.målgrupper.any { it.status == Vilkårstatus.NY && it.resultat == ResultatVilkårperiode.OPPFYLT }) {
            "Opphør er et ugyldig vedtaksresultat fordi det er lagt inn nye målgrupper med oppfylte vilkår"
        }
        brukerfeilHvis(vilkårperioder.aktiviteter.any { it.status == Vilkårstatus.NY && it.resultat == ResultatVilkårperiode.OPPFYLT }) {
            "Opphør er et ugyldig vedtaksresultat fordi det er lagt inn nye aktiviteter med oppfylte vilkår"
        }
    }

    private fun validerIngenEndredePerioderMedTomEtterOpphørsdato(
        vilkårperioder: Vilkårperioder,
        vilkår: List<Vilkår>,
        opphørsdato: LocalDate,
    ) {
        vilkårperioder.målgrupper.forEach { vilkårperiode ->
            brukerfeilHvis(vilkårperiode.erOppfyltOgEndret() && vilkårperiode.tom > opphørsdato) {
                "Opphør er et ugyldig vedtaksresultat fordi til og med dato for endret målgruppe er etter opphørsdato"
            }
        }

        vilkårperioder.aktiviteter.forEach { vilkårperiode ->
            brukerfeilHvis(vilkårperiode.erOppfyltOgEndret() && vilkårperiode.tom > opphørsdato) {
                "Opphør er et ugyldig vedtaksresultat fordi til og med dato for endret aktivitet er etter opphørsdato"
            }
        }
        vilkår.forEach { enkeltVilkår ->
            if (enkeltVilkår.erOppfyltOgEndret()) {
                val tom = enkeltVilkår.tom ?: error("Til og med dato er påkrevd for endret vilkår")
                val erUgyldig =
                    if (enkeltVilkår.type == VilkårType.PASS_BARN) {
                        YearMonth.from(tom) > YearMonth.from(opphørsdato)
                    } else {
                        tom > opphørsdato
                    }
                brukerfeilHvis(
                    erUgyldig,
                ) { "Opphør er et ugyldig vedtaksresultat fordi til og med dato for endret vilkår er etter opphørsdato" }
            }
        }
    }

    private fun Vilkårperiode.erOppfyltOgEndret(): Boolean = (status == Vilkårstatus.ENDRET) && (resultat == ResultatVilkårperiode.OPPFYLT)

    private fun Vilkår.erOppfyltOgEndret(): Boolean = (status == VilkårStatus.ENDRET) && (resultat == Vilkårsresultat.OPPFYLT)
}
