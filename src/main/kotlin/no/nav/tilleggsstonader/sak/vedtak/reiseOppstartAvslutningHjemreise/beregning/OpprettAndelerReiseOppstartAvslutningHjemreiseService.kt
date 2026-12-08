package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.TilkjentYtelseService
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.mapTilAndelerTilkjentYtelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.ROAHVilkårService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import org.springframework.stereotype.Service

@Service
class OpprettAndelerReiseOppstartAvslutningHjemreiseService(
    private val tilkjentYtelseService: TilkjentYtelseService,
    private val vedtakService: VedtakService,
    private val vilkårperiodeService: VilkårperiodeService,
    private val roahVilkårService: ROAHVilkårService,
) {
    fun lagreAndelerForBehandling(saksbehandling: Saksbehandling) {
        val vedtak =
            vedtakService.hentVedtak<InnvilgelseEllerOpphørReiseOppstartAvslutningHjemreise>(saksbehandling.id)
        val beregningsresultat = vedtak.data.beregningsresultat
        val vedtaksperioder = vedtak.data.vedtaksperioder
        val aktiviteter = vilkårperiodeService.hentVilkårperioder(saksbehandling.id).aktiviteter
        val oppfylteParaplyvilkår =
            roahVilkårService.hentOppfylteParaplyvilkår(saksbehandling.id)

        val andeler =
            beregningsresultat.perioder.flatMap {
                it.mapTilAndelerTilkjentYtelse(
                    saksbehandling = saksbehandling,
                    vedtaksperioder = vedtaksperioder,
                    aktiviteter = aktiviteter,
                    paraplyvilkår = oppfylteParaplyvilkår,
                )
            }

        tilkjentYtelseService.lagreTilkjentYtelse(
            behandlingId = saksbehandling.id,
            andeler = andeler,
        )
    }
}
