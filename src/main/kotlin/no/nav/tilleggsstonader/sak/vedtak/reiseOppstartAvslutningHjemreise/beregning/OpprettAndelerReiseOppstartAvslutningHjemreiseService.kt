package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.TilkjentYtelseService
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.mapTilAndelTilkjentYtelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.mapTilVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import org.springframework.stereotype.Service

@Service
class OpprettAndelerReiseOppstartAvslutningHjemreiseService(
    private val tilkjentYtelseService: TilkjentYtelseService,
    private val vedtakService: VedtakService,
    private val vilkårperiodeService: VilkårperiodeService,
    private val vilkårService: VilkårService,
) {
    fun lagreAndelerForBehandling(saksbehandling: Saksbehandling) {
        val vedtak =
            vedtakService.hentVedtak<InnvilgelseEllerOpphørReiseOppstartAvslutningHjemreise>(saksbehandling.id)
        val beregningsresultat = vedtak.data.beregningsresultat
        val vedtaksperioder = vedtak.data.vedtaksperioder
        val aktiviteter = vilkårperiodeService.hentVilkårperioder(saksbehandling.id).aktiviteter
        val reisevilkår =
            vilkårService
                .hentOppfylteReiseOppstartAvslutningHjemreiseVilkår(saksbehandling.id)
                .map { it.mapTilVilkårROAH() }
                .filterIsInstance<VilkårReise>()

        val andeler =
            beregningsresultat.perioder.flatMap { it.reiser }.map {
                it.mapTilAndelTilkjentYtelse(
                    saksbehandling = saksbehandling,
                    vedtaksperioder = vedtaksperioder,
                    aktiviteter = aktiviteter,
                    reisevilkår = reisevilkår,
                )
            }

        tilkjentYtelseService.lagreTilkjentYtelse(
            behandlingId = saksbehandling.id,
            andeler = andeler,
        )
    }
}
