package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.mergeSammenhengende
import no.nav.tilleggsstonader.kontrakter.felles.overlapperEllerPåfølgesAv
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvisIkke
import no.nav.tilleggsstonader.sak.util.formatertPeriodeNorskFormat
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtaksperiodeBeregning.Companion.mergeSammenhengende as mergeSammenhengendeReiseOppstartAvslutningHjemreise

object ReiseOppstartAvslutningHjemreiseValidering {
    fun List<VilkårReise>.slåSammenPåfølgende(): List<Datoperiode> =
        this
            .map { Datoperiode(fom = it.fom, tom = it.tom) }
            .sorted()
            .mergeSammenhengende { p1, p2 ->
                p1.overlapperEllerPåfølgesAv(p2)
            }

    fun validerFinnesUtgifter(
        oppfylteReiserInnenforVedtaksperiode: List<VilkårReise>,
        vedtakstype: TypeVedtak,
        vedtaksperioder: List<VedtaksperiodeBeregning>,
    ) {
        // Tillat opphør av hele saken
        if (vedtakstype == TypeVedtak.OPPHØR && oppfylteReiserInnenforVedtaksperiode.isEmpty() && vedtaksperioder.isEmpty()) return

        brukerfeilHvis(oppfylteReiserInnenforVedtaksperiode.isEmpty()) {
            "Det er ikke lagt inn noen oppfylte utgiftsperioder"
        }
    }

    fun validerUtgiftHeleVedtaksperioden(
        vedtaksperioder: List<VedtaksperiodeBeregning>,
        oppfylteReiserInnenforVedtaksperiode: List<VilkårReise>,
    ) {
        val vedtaksperioderUtenOppfylteUtgifter =
            vedtaksperioder.filter { vedtaksperiode ->
                oppfylteReiserInnenforVedtaksperiode.slåSammenPåfølgende().none { it.inneholder(vedtaksperiode) }
            }

        brukerfeilHvisIkke(vedtaksperioderUtenOppfylteUtgifter.isEmpty()) {
            formulerFeilmelding(vedtaksperioderUtenOppfylteUtgifter)
        }
    }

    fun formulerFeilmelding(perioderUtenOppfylteUtgifter: List<VedtaksperiodeBeregning>): String {
        val formatertePerioder = perioderUtenOppfylteUtgifter.map { it.formatertPeriodeNorskFormat() }
        val periodetekst =
            when (perioderUtenOppfylteUtgifter.size) {
                1 -> "Vedtaksperioden ${formatertePerioder.first()}"
                else ->
                    "Vedtaksperiodene ${
                        formatertePerioder.dropLast(1).joinToString(", ") + " og " + formatertePerioder.last()
                    }"
            }
        return "$periodetekst mangler oppfylt utgift hele eller deler av perioden."
    }

    fun validerUtgifterStrekkerSegUtenforVedtaksperiodene(
        oppfylteReiserInnenforVedtaksperiode: List<VilkårReise>,
        vedtaksperioder: List<VedtaksperiodeBeregning>,
    ) {
        val alleUtgifterErInnenforVedtaksperioder =
            oppfylteReiserInnenforVedtaksperiode.all { utgift ->
                vedtaksperioder
                    .mergeSammenhengendeReiseOppstartAvslutningHjemreise()
                    .any { it.inneholder(utgift) }
            }

        brukerfeilHvisIkke(alleUtgifterErInnenforVedtaksperioder) {
            "Vi har foreløpig ikke støtte for å beregne når reiseperioder strekker seg utenfor vedtaksperiodene."
        }
    }

    fun List<VilkårReise>.filtrerBortUtgifterSomIkkeOverlapperVedtaksperioder(
        vedtaksperioder: List<VedtaksperiodeBeregning>,
    ): List<VilkårReise> =
        filter { vilkår ->
            vedtaksperioder.any { it.overlapper(vilkår) }
        }
}
