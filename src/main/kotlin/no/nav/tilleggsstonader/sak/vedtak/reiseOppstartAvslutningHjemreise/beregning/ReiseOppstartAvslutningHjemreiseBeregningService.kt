package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.domain.tilVedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.filtrerBortUtgifterSomIkkeOverlapperVedtaksperioder
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerFinnesReiseHeleVedtaksperioden
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerFinnesReiseInnenforVedtaksperiodene
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning.ReiseOppstartAvslutningHjemreiseValidering.validerIngenReiserStrekkerSegUtenforVedtaksperiodene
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
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode

@Service
class ReiseOppstartAvslutningHjemreiseBeregningService(
    private val roahVilkårService: ROAHVilkårService,
    private val vedtaksperiodeValideringService: VedtaksperiodeValideringService,
    private val satsPrivatBilProvider: SatsPrivatBilProvider,
    private val vilkårperiodeService: VilkårperiodeService,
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
        val vedtaksperioderSortert =
            vedtaksperioder.sorted()

        val oppfylteParaplyvilkår = roahVilkårService.hentOppfylteParaplyvilkår(behandling.id)

        val vilkårTilBeregning = oppfylteParaplyvilkår.beholdKunOppfylteReiserSomOverlapperVedtaksperioder(vedtaksperioderSortert)

        validerReiserMotVedtaksperioder(
            vilkårTilBeregning = vilkårTilBeregning,
            typeVedtak = typeVedtak,
            vedtaksperioder = vedtaksperioderSortert,
        )

        return BeregningsresultatROAH(
            perioder = vilkårTilBeregning.mapNotNull { it.beregnPeriode(vedtaksperioderSortert, behandling.stønadstype) },
        )
    }

    private fun VilkårMidlertidigBosted.beregnPeriode(
        vedtaksperioder: List<Vedtaksperiode>,
        stønadstype: Stønadstype,
    ): PeriodeMidlertidigBosted? {
        if (this.reiser.isEmpty()) return null

        return PeriodeMidlertidigBosted(
            globalId = this.globalId,
            adresseOriginaltBosted = this.fakta.fraAdresse,
            adresseMidlertidigBosted = this.fakta.tilAdresse,
            fom = this.fom,
            tom = this.tom,
            tiltaksvariant = finnTiltaksvariant(stønadstype),
            reiser = this.reiser.map { it.beregnReise(vedtaksperioder) },
        )
    }

    private fun VilkårMidlertidigBosted.finnTiltaksvariant(stønadstype: Stønadstype): TypeAktivitet? {
        if (stønadstype == Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO) return null

        val aktivitet =
            vilkårperiodeService.hentAktivitet(aktivitetId, behandlingId)
                ?: feil("Det finnes ingen aktivitet som er knyttet til reisen. AktivitetId=$aktivitetId")

        return aktivitet.tiltaksvariant
            ?: feil("Aktivitet knyttet til reise mangler tiltaksvariant. Det må settes for å kunne utbetale stønad.")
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
    ): BeregningsresultatReiseROAH =
        BeregningsresultatReiseROAH(
            reiseId = reise.reiseId,
            grunnlag =
                BeregningsgrunnlagOffentligTransport(
                    fom = reise.fom,
                    tom = reise.tom,
                    typeReiseformål = fakta.typeReiseformål,
                    utgifter = fakta.utgifterOffentligTransport,
                    begrunnelse = fakta.begrunnelse,
                    vedtaksperioder =
                        vedtaksperioder
                            .filter { it.overlapper(reise) }
                            .sorted(),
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
                begrunnelse = fakta.begrunnelse,
                vedtaksperioder =
                    vedtaksperioder
                        .filter { it.overlapper(reise) }
                        .sorted(),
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

    private fun List<VilkårMidlertidigBosted>.beholdKunOppfylteReiserSomOverlapperVedtaksperioder(vedtaksperioder: List<Vedtaksperiode>) =
        this.map { periodeMidlertidigBosted ->
            periodeMidlertidigBosted.copy(
                reiser =
                    periodeMidlertidigBosted
                        .oppfylteReiser()
                        .filtrerBortUtgifterSomIkkeOverlapperVedtaksperioder(vedtaksperioder.tilVedtaksperiodeBeregning()),
            )
        }

    /**
     * Reiser (utgifter) og vedtaksperioder er gyldige sammen dersom:
     *  - Det finnes minst en reise innenfor vedtaksperiodene (noe kan beregnes)*
     *  - Slått sammen skal det være fullt overlapp mellom reiser og vedtaksperioder (ingen gap)
     *  - Ingen reiser som overlapper en vedtaksperiode skal strekke seg utenfor vedtaksperiodene sammenslått
     *
     *  *Unntak ved opphør
     */
    private fun validerReiserMotVedtaksperioder(
        vilkårTilBeregning: List<VilkårMidlertidigBosted>,
        typeVedtak: TypeVedtak,
        vedtaksperioder: List<Vedtaksperiode>,
    ) {
        val vedtaksperioderBeregning = vedtaksperioder.tilVedtaksperiodeBeregning()
        val reisevilkår =
            vilkårTilBeregning.flatMap { it.reiser }

        validerFinnesReiseInnenforVedtaksperiodene(
            oppfylteReiserInnenforVedtaksperiode = reisevilkår,
            vedtakstype = typeVedtak,
            vedtaksperioder = vedtaksperioderBeregning,
        )

        validerFinnesReiseHeleVedtaksperioden(
            vedtaksperioder = vedtaksperioderBeregning,
            oppfylteReiserInnenforVedtaksperiode = reisevilkår,
        )

        validerIngenReiserStrekkerSegUtenforVedtaksperiodene(
            oppfylteReiserInnenforVedtaksperiode = reisevilkår,
            vedtaksperioder = vedtaksperioderBeregning,
        )
    }
}
