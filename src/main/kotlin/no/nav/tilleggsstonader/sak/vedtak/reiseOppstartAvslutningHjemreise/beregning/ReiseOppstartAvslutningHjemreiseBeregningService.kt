package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.domain.tilVedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.filtrerBortUtgifterSomIkkeOverlapperVedtaksperioder
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerUtgiftHeleVedtaksperioden
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerUtgifterStrekkerSegUtenforVedtaksperiodene
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.*
import no.nav.tilleggsstonader.sak.vedtak.sats.SatsPrivatBilProvider
import no.nav.tilleggsstonader.sak.vedtak.validering.VedtaksperiodeValideringService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode

@Service
class ReiseOppstartAvslutningHjemreiseBeregningService(
    private val vilkårService: VilkårService,
    private val vedtaksperiodeValideringService: VedtaksperiodeValideringService,
    private val satsPrivatBilProvider: SatsPrivatBilProvider,
) {
    fun beregn(
        behandling: Saksbehandling,
        vedtaksperioder: List<Vedtaksperiode>,
        typeVedtak: TypeVedtak,
        beregningsplan: Beregningsplan,
    ): BeregningsresultatROAH {
        vedtaksperiodeValideringService.validerVedtaksperioder(
            vedtaksperioder = vedtaksperioder,
            behandling = behandling,
            typeVedtak = typeVedtak,
        )
        val vedtaksperioderBeregning =
            vedtaksperioder.tilVedtaksperiodeBeregning().sorted()

        val oppfylteVilkårReiseOppstartAvslutningHjemreise =
            vilkårService
                .hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(
                    behandling.id,
                ).map { it.mapTilVilkårROAH() }
                .filtrerKunReisevilkår()
                .sortedBy { it.fom }

        val utgifterTilBeregning =
            oppfylteVilkårReiseOppstartAvslutningHjemreise.filtrerBortUtgifterSomIkkeOverlapperVedtaksperioder(
                vedtaksperioderBeregning,
            )

        validerUtgifter(
            utgifter = utgifterTilBeregning,
            vedtakstype = typeVedtak,
            vedtaksperioder = vedtaksperioder,
        )
        validerUtgiftHeleVedtaksperioden(vedtaksperioder, utgifterTilBeregning)

        validerUtgifterStrekkerSegUtenforVedtaksperiodene(
            utgifterTilBeregning,
            vedtaksperioderBeregning,
        )
        validerFinnesReise(utgifterTilBeregning)

        return BeregningsresultatROAH(
            perioder =
                utgifterTilBeregning
                    .groupBy { it.parentVilkår }
                    .map { (parentId, utgifter) ->
                        PeriodeMidlertidigBosted(
                            globalId = parentId,
                            reiser = utgifter.map { it.beregnReise(vedtaksperioder) },
                        )
                    },
        )
    }

    fun VilkårReise.beregnReise(vedtaksperioder: List<Vedtaksperiode>) =
        when (this.fakta) {
            is FaktaOffentligTransport -> beregnOffentligTransport(this, this.fakta, vedtaksperioder)
            is FaktaPrivatBil -> beregnPrivatBil(this, this.fakta, vedtaksperioder)
            else -> feil("Beregning av reise oppstart, avslutning og hjemreise støtter ikke vilkår av type ${fakta.vilkårType}")
        }

    private fun beregnOffentligTransport(
        reise: VilkårReise,
        fakta: FaktaOffentligTransport,
        vedtaksperioder: List<Vedtaksperiode>,
    ): BeregningsresultatReiseROAH  =
        BeregningsresultatReiseROAH(
            reiseId = reise.reiseId,
            grunnlag =
                BeregningsgrunnlagOffentligTransport(
                    fom = reise.fom,
                    tom = reise.tom,
                    typeReiseformål = fakta.typeReiseformål,
                    utgifter = fakta.utgifterOffentligTransport,
                    vedtaksperioder =
                        vedtaksperioder
                            .filter { it.overlapper(reise) }
                            .map(::VedtaksperiodeGrunnlag),
                ),
            beløp = fakta.utgifterOffentligTransport,
        )

    private fun beregnPrivatBil(
        reise: VilkårReise,
        fakta: FaktaPrivatBil,
        vedtaksperioder: List<Vedtaksperiode>,
    ): BeregningsresultatReiseROAH {
        val sats =
            satsPrivatBilProvider
                .finnRelevantKilometerSatsForPeriode(reise)

        brukerfeilHvis(!sats.bekreftet) {
            "Kilometersatsen for reiseperioden er ikke bekreftet"
        }

        val grunnlag =
            BeregningsgrunnlagPrivatBil(
                fom = reise.fom,
                tom = reise.tom,
                typeReiseformål = fakta.typeReiseformål,
                sats = sats.beløp,
                totalReiseavstand = fakta.reiseavstand,
                vedtaksperioder =
                    vedtaksperioder
                        .filter { it.overlapper(reise) }
                        .map(::VedtaksperiodeGrunnlag),
                ekstrakostnader = fakta.finnEkstrakostnader(),
            )

        return BeregningsresultatReiseROAH(
            reiseId = reise.reiseId,
            grunnlag = grunnlag,
            beløp = beregnBelopForPrivatBil(grunnlag),
        )
    }

    private fun beregnBelopForPrivatBil(grunnlag: BeregningsgrunnlagPrivatBil): BigDecimal {
        val kjøreutgift = grunnlag.totalReiseavstand.multiply(grunnlag.sats)
        return (kjøreutgift + grunnlag.ekstrakostnader.totalsum).setScale(0, RoundingMode.HALF_UP)
    }

    private fun FaktaPrivatBil.finnEkstrakostnader() =
        Ekstrakostnader(
            bompenger = this.bompenger.utenNullKroner(),
            fergekostnad = this.fergekostnad.utenNullKroner(),
            parkering = this.parkering.utenNullKroner(),
            piggdekkavgift = this.piggdekkavgift.utenNullKroner(),
        )

    private fun BigDecimal?.utenNullKroner() = this?.takeUnless { it.signum() == 0 }

    private fun List<VilkårROAH>.filtrerKunReisevilkår() = filterIsInstance<VilkårReise>()
}

private fun validerFinnesReise(vilkår: List<VilkårReise>) {
    brukerfeilHvis(vilkår.isEmpty()) {
        "Innvilgelse er ikke et gyldig vedtaksresultat når det ikke er lagt inn perioder med reise"
    }
}

fun validerUtgifter(
    utgifter: List<VilkårReise>,
    vedtakstype: TypeVedtak,
    vedtaksperioder: List<Vedtaksperiode>,
) {
    // Tillat opphør av hele saken
    if (vedtakstype == TypeVedtak.OPPHØR && utgifter.isEmpty() && vedtaksperioder.isEmpty()) return

    brukerfeilHvis(utgifter.isEmpty()) {
        "Det er ikke lagt inn noen oppfylte utgiftsperioder"
    }

    val ikkePositivUtgift =
        utgifter
            .mapNotNull {
                (it.fakta as? FaktaOffentligTransport)
                    ?.utgifterOffentligTransport
            }.firstOrNull { it < 0.toBigDecimal() }

    feilHvis(ikkePositivUtgift != null) {
        "Utgiftsperioder inneholder ugyldig utgift: $ikkePositivUtgift"
    }
}
