package no.nav.tilleggsstonader.sak.vedtak.dagligReise.beregning

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.oppfølgingskontor.OppfølgingskontorService
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.beregning.offentligTransport.OffentligTransportBeregningService
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.beregning.piggdekk.PiggdekkBeregning
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.beregning.privatBil.PrivatBilRammevedtakBeregningService
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatDagligReise
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.RammevedtakPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.VilkårDagligReiseMapper.mapTilVilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.VilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.DagligReisePiggdekkVilkårService
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class DagligReiseBeregningService(
    private val vilkårService: VilkårService,
    private val dagligReiseVedtaksperioderValideringService: DagligReiseVedtaksperioderValideringService,
    private val offentligTransportBeregningService: OffentligTransportBeregningService,
    private val privatBilRammevedtakBeregningService: PrivatBilRammevedtakBeregningService,
    private val oppfølgingskontorService: OppfølgingskontorService,
    private val vedtakService: VedtakService,
    private val piggdekkVilkårService: DagligReisePiggdekkVilkårService,
) {
    fun beregnOffentligTransportOgRammevedtak(
        vedtaksperioder: List<Vedtaksperiode>,
        behandling: Saksbehandling,
        beregningsplan: Beregningsplan,
        typeVedtak: TypeVedtak,
    ): BeregningDagligReise {
        dagligReiseVedtaksperioderValideringService.validerVedtaksperioder(
            vedtaksperioder = vedtaksperioder,
            behandling = behandling,
            typeVedtak = typeVedtak,
        )

        val oppfylteVilkårDagligReise =
            vilkårService.hentOppfylteDagligReiseVilkår(behandling.id).map { it.mapTilVilkårDagligReise() }

        if (typeVedtak == TypeVedtak.INNVILGELSE) {
            validerFinnesReiser(oppfylteVilkårDagligReise)
        }

        val brukersNavKontor =
            if (behandling.stønadstype == Stønadstype.DAGLIG_REISE_TSR) {
                oppfølgingskontorService.hentOppfølgingskontoropplysninger(behandling.ident).hentKontorForUtbetaling().id
            } else {
                null
            }

        val forrigeVedtak =
            behandling.forrigeIverksatteBehandlingId
                ?.let { vedtakService.hentVedtak<InnvilgelseEllerOpphørDagligReise>(it).data }

        val offentligTransport =
            offentligTransportBeregningService.beregn(
                vedtaksperioder = vedtaksperioder,
                oppfylteVilkårDagligReise = oppfylteVilkårDagligReise,
                forrigeBeregningsresultat = forrigeVedtak?.beregningsresultat?.offentligTransport,
                brukersNavKontor = brukersNavKontor,
                beregningsplan = beregningsplan,
                behandling = behandling,
            )

        val rammevedtakPrivatBil =
            privatBilRammevedtakBeregningService.beregnRammevedtak(
                vedtaksperioder = vedtaksperioder,
                oppfylteVilkårDagligReise = oppfylteVilkårDagligReise,
                behandlingId = behandling.id,
                typeVedtak = typeVedtak,
                forrigeRammevedtakPrivatBil = forrigeVedtak?.rammevedtakPrivatBil,
                beregningsplan = beregningsplan,
            )

        val piggdekk =
            PiggdekkBeregning.beregn(
                piggdekkvilkår = piggdekkVilkårService.hentVilkårForBehandling(behandling.id),
                oppfylteVilkårDagligReise = oppfylteVilkårDagligReise,
                rammevedtakPrivatBil = rammevedtakPrivatBil,
                forrigeBeregningsresultat = forrigeVedtak?.beregningsresultat?.piggdekk,
                stønadstype = behandling.stønadstype,
                brukersNavKontor = brukersNavKontor,
                dagensDato = LocalDate.now(),
            )

        return BeregningDagligReise(
            beregningsresultatDagligReise =
                BeregningsresultatDagligReise(
                    offentligTransport = offentligTransport,
                    privatBil = null,
                    piggdekk = piggdekk,
                ),
            rammevedtakPrivatBil = rammevedtakPrivatBil,
        )
    }
}

private fun validerFinnesReiser(vilkår: List<VilkårDagligReise>) {
    brukerfeilHvis(vilkår.isEmpty()) {
        "Innvilgelse er ikke et gyldig vedtaksresultat når det ikke er lagt inn perioder med reise"
    }
}

data class BeregningDagligReise(
    val beregningsresultatDagligReise: BeregningsresultatDagligReise,
    val rammevedtakPrivatBil: RammevedtakPrivatBil?,
)

// NOTE: Added by edit -- will be formatted by spotless
