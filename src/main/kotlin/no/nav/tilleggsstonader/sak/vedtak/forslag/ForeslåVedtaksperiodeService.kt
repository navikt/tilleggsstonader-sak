package no.nav.tilleggsstonader.sak.vedtak.forslag

import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.gjelderReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.GrunnlagForVedtaksperiode
import no.nav.tilleggsstonader.sak.felles.domain.grunnlagForVedtaksperiode
import no.nav.tilleggsstonader.sak.tidligsteendring.UtledTidligsteEndringService
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.ROAHVilkårService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import org.springframework.stereotype.Service

/**
 * TODO 1 - Burde forholde seg til arenaTom når man foreslår vedtaksperioder
 */
@Service
class ForeslåVedtaksperiodeService(
    private val behandlingService: BehandlingService,
    private val vilkårperiodeService: VilkårperiodeService,
    private val vilkårService: VilkårService,
    private val roahVilkårService: ROAHVilkårService,
    private val vedtakService: VedtakService,
    private val utledTidligsteEndringService: UtledTidligsteEndringService,
) {
    fun foreslåPerioder(behandlingId: BehandlingId): List<Vedtaksperiode> {
        val saksbehandling = behandlingService.hentSaksbehandling(behandlingId)

        val vilkårperioder = vilkårperiodeService.hentVilkårperioder(saksbehandling.id)
        val forrigeVedtaksperioder =
            saksbehandling.forrigeIverksatteBehandlingId?.let {
                vedtakService.hentVedtaksperioder(it)
            } ?: emptyList()
        val tidligsteEndring =
            utledTidligsteEndringService.utledTidligsteEndringIgnorerVedtaksperioder(saksbehandling.id)
        return when (saksbehandling.stønadstype.grunnlagForVedtaksperiode) {
            GrunnlagForVedtaksperiode.MÅLGRUPPE_AKTIVITET_OG_VILKÅR ->
                ForeslåVedtaksperiode.finnVedtaksperiode(
                    vilkårperioder = vilkårperioder,
                    forenkletVilkår = hentForenkletVilkår(saksbehandling),
                    forrigeVedtaksperioder = forrigeVedtaksperioder,
                    tidligsteEndring = tidligsteEndring,
                )

            GrunnlagForVedtaksperiode.MÅLGRUPPE_OG_VILKÅR ->
                ForeslåVedtaksperiode.finnVedtaksperiodeUtenAktivitet(
                    vilkårperioder = vilkårperioder,
                    forenkletVilkår = hentForenkletVilkår(saksbehandling),
                    forrigeVedtaksperioder = forrigeVedtaksperioder,
                    tidligsteEndring = tidligsteEndring,
                )

            GrunnlagForVedtaksperiode.MÅLGRUPPE_OG_AKTIVITET ->
                ForeslåVedtaksperiode.finnVedtaksperiodeUtenVilkår(
                    vilkårperioder = vilkårperioder,
                    forrigeVedtaksperioder = forrigeVedtaksperioder,
                    tidligsteEndring = tidligsteEndring,
                )
        }
    }

    /** Paraplyvilkår (midlertidig bosted for ROAH) gir ikke rett i seg selv. Det er reisene under som gir grunnlag for vedtaksperioder. */
    private fun hentForenkletVilkår(behandling: Saksbehandling): List<Datoperiode> {
        if (behandling.stønadstype.gjelderReiseOppstartAvslutningHjemreise()) {
            return roahVilkårService
                .hentParaplyvilkår(behandling.id)
                .flatMap { it.reiser }
                .filter { it.resultat.erOppfylt() }
                .map { Datoperiode(fom = it.fom, tom = it.tom) }
        }
        return vilkårService
            .hentVilkår(behandling.id)
            .validerIkkeROAHVilkår()
            .filter { it.resultat.erOppfylt() }
            .filter { it.fom != null && it.tom != null }
            .map { Datoperiode(fom = it.fom!!, tom = it.tom!!) }
    }

    private fun List<Vilkår>.validerIkkeROAHVilkår(): List<Vilkår> =
        apply {
            feilHvis(
                any {
                    it.type.gjelderStønader.any { it.gjelderReiseOppstartAvslutningHjemreise() }
                },
            ) {
                "Forventer ikke ROAH-vilkår for denne behandlingen når foreslår vedtaksperioder"
            }
        }
}
