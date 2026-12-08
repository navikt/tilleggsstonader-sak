package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vedtak.domain.tilVedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.filtrerBortUtgifterSomIkkeOverlapperVedtaksperioder
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerFinnesUtgifter
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerUtgiftHeleVedtaksperioden
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerUtgifterStrekkerSegUtenforVedtaksperiodene
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatReiseROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.Ekstrakostnader
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.PeriodeMidlertidigBosted
import no.nav.tilleggsstonader.sak.vedtak.sats.SatsPrivatBilProvider
import no.nav.tilleggsstonader.sak.vedtak.validering.VedtaksperiodeValideringService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.ROAHVilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode

@Service
class ReiseOppstartAvslutningHjemreiseBeregningService(
    private val roahVilkårService: ROAHVilkårService,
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

        val oppfylteParaplyvilkår = roahVilkårService.hentOppfylteParaplyvilkår(behandling.id)

        val vilkårTilBeregning =
            oppfylteParaplyvilkår.map { vilkår ->
                vilkår.copy(
                    reiser =
                        vilkår
                            .oppfylteReiser()
                            .filtrerBortUtgifterSomIkkeOverlapperVedtaksperioder(vedtaksperioderBeregning),
                )
            }

        validerVilkår(
            vilkårTilBeregning = vilkårTilBeregning,
            vedtakstype = typeVedtak,
            vedtaksperioder = vedtaksperioderBeregning,
        )

        return BeregningsresultatROAH(
            perioder = vilkårTilBeregning.mapNotNull { it.beregnPeriode(vedtaksperioderBeregning) },
        )
    }

    private fun VilkårMidlertidigBosted.beregnPeriode(vedtaksperioder: List<VedtaksperiodeBeregning>): PeriodeMidlertidigBosted? {
        if (this.reiser.isEmpty()) return null

        return PeriodeMidlertidigBosted(
            globalId = this.globalId,
            adresseOriginaltBosted = this.fakta.fraAdresse,
            adresseMidlertidigBosted = this.fakta.tilAdresse,
            fom = this.fom,
            tom = this.tom,
            reiser = this.reiser.map { it.beregnReise(vedtaksperioder) },
        )
    }

    fun VilkårReise.beregnReise(vedtaksperioder: List<VedtaksperiodeBeregning>) =
        when (this.fakta) {
            is FaktaOffentligTransport -> beregnOffentligTransport(this, this.fakta, vedtaksperioder)
            is FaktaPrivatBil -> beregnPrivatBil(this, this.fakta, vedtaksperioder)
            else -> feil("Beregning av reise oppstart, avslutning og hjemreise støtter ikke vilkår av type ${fakta.vilkårType}")
        }

    private fun beregnOffentligTransport(
        reise: VilkårReise,
        fakta: FaktaOffentligTransport,
        vedtaksperioder: List<VedtaksperiodeBeregning>,
    ): BeregningsresultatReiseROAH =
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
                            .filter { it.overlapper(reise) },
                ),
            beløp = fakta.utgifterOffentligTransport,
        )

    private fun beregnPrivatBil(
        reise: VilkårReise,
        fakta: FaktaPrivatBil,
        vedtaksperioder: List<VedtaksperiodeBeregning>,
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
                        .filter { it.overlapper(reise) },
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

    private fun validerVilkår(
        vilkårTilBeregning: List<VilkårMidlertidigBosted>,
        vedtakstype: TypeVedtak,
        vedtaksperioder: List<VedtaksperiodeBeregning>,
    ) {
        val reisevilkår =
            vilkårTilBeregning.flatMap { it.reiser }

        validerFinnesUtgifter(
            oppfylteReiserInnenforVedtaksperiode = reisevilkår,
            vedtakstype = vedtakstype,
            vedtaksperioder = vedtaksperioder,
        )

        validerUtgiftHeleVedtaksperioden(
            vedtaksperioder = vedtaksperioder,
            oppfylteReiserInnenforVedtaksperiode = reisevilkår,
        )

        validerUtgifterStrekkerSegUtenforVedtaksperiodene(
            oppfylteReiserInnenforVedtaksperiode = reisevilkår,
            vedtaksperioder = vedtaksperioder,
        )
    }
}
