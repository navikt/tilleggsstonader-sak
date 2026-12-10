package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.TilkjentYtelseService
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.mapTilAndelerTilkjentYtelse
import org.springframework.stereotype.Service

@Service
class OpprettAndelerReiseOppstartAvslutningHjemreiseService(
    private val tilkjentYtelseService: TilkjentYtelseService,
    private val vedtakService: VedtakService,
) {
    fun lagreAndelerForBehandling(saksbehandling: Saksbehandling) {
        val vedtak =
            vedtakService.hentVedtak<InnvilgelseEllerOpphørReiseOppstartAvslutningHjemreise>(saksbehandling.id)
        val beregningsresultat = vedtak.data.beregningsresultat
        val vedtaksperioder = vedtak.data.vedtaksperioder

        val andeler =
            beregningsresultat.perioder.flatMap {
                it.mapTilAndelerTilkjentYtelse(
                    saksbehandling = saksbehandling,
                    vedtaksperioder = vedtaksperioder,
                )
            }

        tilkjentYtelseService.lagreTilkjentYtelse(
            behandlingId = saksbehandling.id,
            andeler = andeler,
        )
    }
}
