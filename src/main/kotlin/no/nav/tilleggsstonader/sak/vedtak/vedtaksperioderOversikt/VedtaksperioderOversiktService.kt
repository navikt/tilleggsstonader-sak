package no.nav.tilleggsstonader.sak.vedtak.vedtaksperioderOversikt

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FagsakId
import no.nav.tilleggsstonader.sak.felles.domain.FagsakPersonId
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.boutgifter.detaljerteVedtaksperioder.DetaljertVedtaksperiodeBoutgifter
import no.nav.tilleggsstonader.sak.vedtak.boutgifter.detaljerteVedtaksperioder.DetaljertVedtaksperioderBoutgifterMapper.finnDetaljerteVedtaksperioder
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.detaljerteVedtaksperioder.DetaljertVedtaksperiodeDagligReise
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.detaljerteVedtaksperioder.DetaljertVedtaksperioderDagligReiseMapper.finnDetaljerteVedtaksperioderDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.DetaljertVedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørBoutgifter
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørFlytting
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørLæremidler
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørReiseTilSamling
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksdata
import no.nav.tilleggsstonader.sak.vedtak.flytting.detaljerteVedtaksperioder.DetaljertVedtaksperiodeFlytting
import no.nav.tilleggsstonader.sak.vedtak.flytting.detaljerteVedtaksperioder.tilDetaljerteVedtaksperioder
import no.nav.tilleggsstonader.sak.vedtak.læremidler.detaljerteVedtaksperioder.DetaljertVedtaksperiodeLæremidler
import no.nav.tilleggsstonader.sak.vedtak.læremidler.detaljerteVedtaksperioder.DetaljertVedtaksperioderLæremidlerMapper.finnDetaljerteVedtaksperioder
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.detaljerteVedtaksperioder.DetaljertVedtaksperiodePassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.detaljerteVedtaksperioder.DetaljertVedtaksperioderPassAvBarnMapper.finnDetaljerteVedtaksperioder
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.detaljerteVedtaksperioder.DetaljertVedtaksperiodeReiseTilSamling
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.detaljerteVedtaksperioder.DetaljertVedtaksperioderReiseTilSamlingMapper.finnDetaljerteVedtaksperioder
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseVilkårFakta
import org.springframework.stereotype.Service

@Service
class VedtaksperioderOversiktService(
    private val fagsakService: FagsakService,
    private val behandlingService: BehandlingService,
    private val vedtakService: VedtakService,
    private val vilkårService: VilkårService,
) {
    /**
     * Oversikten baserer seg på vedtaksperiodene fra beregningsresultatet, som inneholder mer
     * detaljert informasjon spesifikk for stønadstypen.
     * De er derfor ikke nødvendigvis en til en med vedtaksperiodene som saksbehandler registrerer.
     */
    fun hentVedtaksperioderOversikt(fagsakPersonId: FagsakPersonId): VedtaksperioderOversikt {
        val fagsaker = fagsakService.finnFagsakerForFagsakPersonId(fagsakPersonId)

        return VedtaksperioderOversikt(
            tilsynBarn = fagsaker.passAvBarn?.let { oppsummerVedtaksperioderPassAvBarn(it.id) } ?: emptyList(),
            læremidler = fagsaker.læremidler?.let { oppsummerVedtaksperioderLæremidler(it.id) } ?: emptyList(),
            boutgifter = fagsaker.boutgifter?.let { oppsummerVedtaksperioderBoutgifter(it.id) } ?: emptyList(),
            dagligReiseTso =
                fagsaker.dagligReiseTso?.let { oppsummerVedtaksperioderDagligReiseTso(it.id) }
                    ?: emptyList(),
            dagligReiseTsr =
                fagsaker.dagligReiseTsr?.let { oppsummerVedtaksperioderDagligReiseTsr(it.id) }
                    ?: emptyList(),
            reiseTilSamlingTso =
                fagsaker.reiseTilSamlingTso?.let {
                    oppsummerVedtaksperioderReiseTilSamling(it.id, Stønadstype.REISE_TIL_SAMLING_TSO)
                } ?: emptyList(),
            reiseTilSamlingTsr =
                fagsaker.reiseTilSamlingTsr?.let {
                    oppsummerVedtaksperioderReiseTilSamling(it.id, Stønadstype.REISE_TIL_SAMLING_TSR)
                } ?: emptyList(),
            flyttingTso =
                fagsaker.flyttingTso?.let { oppsummerVedtaksperioderFlytting(it.id, Stønadstype.FLYTTING_TSO) }
                    ?: emptyList(),
            flyttingTsr =
                fagsaker.flyttingTsr?.let { oppsummerVedtaksperioderFlytting(it.id, Stønadstype.FLYTTING_TSR) }
                    ?: emptyList(),
        )
    }

    fun hentDetaljerteVedtaksperioderForBehandling(behandlingId: BehandlingId): List<DetaljertVedtaksperiode> {
        val behandling = behandlingService.hentSaksbehandling(behandlingId)

        return when (behandling.stønadstype) {
            Stønadstype.BARNETILSYN,
            Stønadstype.LÆREMIDLER,
            Stønadstype.BOUTGIFTER,
            ->
                finnDetaljerteVedtaksperioderInnenforSammeEnhet(behandling = behandling)

            Stønadstype.DAGLIG_REISE_TSR,
            Stønadstype.DAGLIG_REISE_TSO,
            ->
                finnDetaljerteVedtaksperioderForDagligReise(behandling = behandling)

            Stønadstype.REISE_TIL_SAMLING_TSO,
            Stønadstype.REISE_TIL_SAMLING_TSR,
            ->
                finnDetaljerteVedtaksperioderForReiseTilSamling(behandling = behandling)
            Stønadstype.FLYTTING_TSO,
            Stønadstype.FLYTTING_TSR,
            ->
                finnDetaljerteVedtaksperioderForFlytting(behandling = behandling)
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
            -> TODO()
            Stønadstype.REISE_ARBEID -> error("Vedtaksperioder er ikke støttet for reise for å komme i arbeid")
        }
    }

    private fun finnDetaljerteVedtaksperioderInnenforSammeEnhet(behandling: Saksbehandling?): List<DetaljertVedtaksperiode> {
        val vedtaksdata = behandling?.forrigeIverksatteBehandlingId?.let { vedtakService.hentVedtak(it)?.data }
        return when (vedtaksdata) {
            is InnvilgelseEllerOpphørPassAvBarn -> vedtaksdata.finnDetaljerteVedtaksperioder()
            is InnvilgelseEllerOpphørLæremidler -> vedtaksdata.finnDetaljerteVedtaksperioder()
            is InnvilgelseEllerOpphørBoutgifter -> vedtaksdata.finnDetaljerteVedtaksperioder()
            null -> emptyList()
            else -> error("Vi støtter ikke å hente detaljertevedtaksperioder innenfor samme enhet for ${vedtaksdata::class.java}")
        }
    }

    private fun finnDetaljerteVedtaksperioderForDagligReise(behandling: Saksbehandling): List<DetaljertVedtaksperiode> {
        val fagsak = fagsakService.finnFagsakerForFagsakPersonId(behandling.fagsakPersonId)
        val fagsakIdDagligReiseTso = fagsak.dagligReiseTso?.id
        val fagsakIdDagligReiseTsr = fagsak.dagligReiseTsr?.id

        val vedtaksdataTso =
            fagsakIdDagligReiseTso?.let {
                hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørDagligReise>(fagsakId = it)
            }
        val vedtaksdataTsr =
            fagsakIdDagligReiseTsr?.let {
                hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørDagligReise>(fagsakId = it)
            }
        val behandlingIdDagligReiseTso =
            fagsakIdDagligReiseTso?.let {
                behandlingService.finnSisteIverksatteBehandling(fagsakIdDagligReiseTso)?.id
            }
        val behandlingIdDagligReiseTsr =
            fagsakIdDagligReiseTsr?.let {
                behandlingService.finnSisteIverksatteBehandling(fagsakIdDagligReiseTsr)?.id
            }
        val adresserTso = behandlingIdDagligReiseTso?.let { hentAdresser(it) }.orEmpty()
        val adresserTsr = behandlingIdDagligReiseTsr?.let { hentAdresser(it) }.orEmpty()

        return finnDetaljerteVedtaksperioderDagligReise(
            vedtaksdataTso = vedtaksdataTso,
            vedtaksdataTsr = vedtaksdataTsr,
            adresserTso = adresserTso,
            adresserTsr = adresserTsr,
        )
    }

    private fun oppsummerVedtaksperioderPassAvBarn(fagsakId: FagsakId): List<DetaljertVedtaksperiodePassAvBarn> {
        val vedtakForSisteIverksatteBehandling =
            hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørPassAvBarn>(fagsakId)
                ?: return emptyList()

        return vedtakForSisteIverksatteBehandling.finnDetaljerteVedtaksperioder().sortedByDescending { it.fom }
    }

    private fun oppsummerVedtaksperioderLæremidler(fagsakId: FagsakId): List<DetaljertVedtaksperiodeLæremidler> {
        val vedtakForSisteIverksatteBehandling =
            hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørLæremidler>(fagsakId)
                ?: return emptyList()

        return vedtakForSisteIverksatteBehandling.finnDetaljerteVedtaksperioder().sortedByDescending { it.fom }
    }

    private fun oppsummerVedtaksperioderBoutgifter(fagsakId: FagsakId): List<DetaljertVedtaksperiodeBoutgifter> {
        val vedtakForSisteIverksatteBehandling =
            hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørBoutgifter>(fagsakId)
                ?: return emptyList()

        return vedtakForSisteIverksatteBehandling.finnDetaljerteVedtaksperioder().sortedByDescending { it.fom }
    }

    private fun oppsummerVedtaksperioderDagligReiseTso(fagsakId: FagsakId): List<DetaljertVedtaksperiodeDagligReise> {
        val behandlingId = behandlingService.finnSisteIverksatteBehandling(fagsakId)?.id
        val adresserTso = hentAdresser(behandlingId)
        val vedtakForSisteIverksatteBehandling =
            hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørDagligReise>(fagsakId)
                ?: return emptyList()

        return finnDetaljerteVedtaksperioderDagligReise(
            vedtaksdataTso = vedtakForSisteIverksatteBehandling,
            vedtaksdataTsr = null,
            adresserTso = adresserTso,
            adresserTsr = emptyMap(),
        )
    }

    private fun oppsummerVedtaksperioderDagligReiseTsr(fagsakId: FagsakId): List<DetaljertVedtaksperiodeDagligReise> {
        val behandlingId = behandlingService.finnSisteIverksatteBehandling(fagsakId)?.id
        val adresserTsr = hentAdresser(behandlingId)
        val vedtakForSisteIverksatteBehandling =
            hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørDagligReise>(fagsakId)
                ?: return emptyList()

        return finnDetaljerteVedtaksperioderDagligReise(
            vedtaksdataTso = null,
            vedtaksdataTsr = vedtakForSisteIverksatteBehandling,
            adresserTso = emptyMap(),
            adresserTsr = adresserTsr,
        )
    }

    private fun finnDetaljerteVedtaksperioderForReiseTilSamling(behandling: Saksbehandling): List<DetaljertVedtaksperiode> {
        val fagsaker = fagsakService.finnFagsakerForFagsakPersonId(behandling.fagsakPersonId)
        val fagsakIdTso = fagsaker.reiseTilSamlingTso?.id
        val fagsakIdTsr = fagsaker.reiseTilSamlingTsr?.id

        val vedtaksdataTso =
            fagsakIdTso?.let { hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørReiseTilSamling>(it) }
        val vedtaksdataTsr =
            fagsakIdTsr?.let { hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørReiseTilSamling>(it) }

        return listOfNotNull(
            vedtaksdataTso?.finnDetaljerteVedtaksperioder(Stønadstype.REISE_TIL_SAMLING_TSO),
            vedtaksdataTsr?.finnDetaljerteVedtaksperioder(Stønadstype.REISE_TIL_SAMLING_TSR),
        ).flatten()
            .sortedByDescending { it.fom }
    }

    private fun finnDetaljerteVedtaksperioderForFlytting(behandling: Saksbehandling): List<DetaljertVedtaksperiodeFlytting> {
        val fagsaker = fagsakService.finnFagsakerForFagsakPersonId(behandling.fagsakPersonId)
        val vedtaksdataTso =
            fagsaker.flyttingTso?.id?.let {
                hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørFlytting>(it)
            }
        val vedtaksdataTsr =
            fagsaker.flyttingTsr?.id?.let {
                hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørFlytting>(it)
            }

        return listOfNotNull(
            vedtaksdataTso?.beregningsresultat?.tilDetaljerteVedtaksperioder(Stønadstype.FLYTTING_TSO),
            vedtaksdataTsr?.beregningsresultat?.tilDetaljerteVedtaksperioder(Stønadstype.FLYTTING_TSR),
        ).flatten()
            .sortedByDescending { it.flyttedato }
    }

    private fun oppsummerVedtaksperioderReiseTilSamling(
        fagsakId: FagsakId,
        stønadstype: Stønadstype,
    ): List<DetaljertVedtaksperiodeReiseTilSamling> =
        hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørReiseTilSamling>(fagsakId)
            ?.finnDetaljerteVedtaksperioder(stønadstype)
            ?: emptyList()

    private fun oppsummerVedtaksperioderFlytting(
        fagsakId: FagsakId,
        stønadstype: Stønadstype,
    ): List<DetaljertVedtaksperiodeFlytting> =
        hentVedtaksdataForSisteIverksatteBehandling<InnvilgelseEllerOpphørFlytting>(fagsakId)
            ?.beregningsresultat
            ?.tilDetaljerteVedtaksperioder(stønadstype)
            ?: emptyList()

    private inline fun <reified T : Vedtaksdata> hentVedtaksdataForSisteIverksatteBehandling(fagsakId: FagsakId): T? =
        behandlingService.finnSisteIverksatteBehandling(fagsakId)?.let {
            vedtakService.hentVedtak<T>(it.id).data
        }

    private fun hentAdresser(behandlingId: BehandlingId?): Map<ReiseId, String> =
        behandlingId
            ?.let { vilkårService.hentVilkår(it) }
            ?.mapNotNull { vilkår ->
                (vilkår.fakta as? ReiseVilkårFakta)?.let { fakta ->
                    fakta.reiseId to (fakta.adresse ?: "adresse mangler")
                }
            }?.toMap()
            .orEmpty()
}
