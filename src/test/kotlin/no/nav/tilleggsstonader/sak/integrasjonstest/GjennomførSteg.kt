package no.nav.tilleggsstonader.sak.integrasjonstest

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.felles.gjelderDagligReise
import no.nav.tilleggsstonader.kontrakter.felles.gjelderReiseTilSamling
import no.nav.tilleggsstonader.sak.IntegrationTest
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegController
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegFerdigstiltResponse
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.brev.GenererPdfRequest
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.integrasjonstest.dsl.BehandlingTestdataDsl
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.tasks.kjørTasksKlareForProsessering
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.tilordneÅpenBehandlingOppgaveForBehandling
import no.nav.tilleggsstonader.sak.integrasjonstest.testdata.tilVedtaksperiodeTsrDto
import no.nav.tilleggsstonader.sak.vedtak.boutgifter.dto.AvslagBoutgifterDto
import no.nav.tilleggsstonader.sak.vedtak.boutgifter.dto.InnvilgelseBoutgifterRequest
import no.nav.tilleggsstonader.sak.vedtak.boutgifter.dto.OpphørBoutgifterRequest
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.dto.AvslagDagligReiseDto
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.dto.InnvilgelseDagligReiseTsoRequest
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.dto.InnvilgelseDagligReiseTsrRequest
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.dto.OpphørDagligReiseRequest
import no.nav.tilleggsstonader.sak.vedtak.domain.ÅrsakAvslag
import no.nav.tilleggsstonader.sak.vedtak.dto.VedtaksperiodeDto
import no.nav.tilleggsstonader.sak.vedtak.flytting.dto.AvslagFlyttingDto
import no.nav.tilleggsstonader.sak.vedtak.flytting.dto.InnvilgelseFlyttingRequest
import no.nav.tilleggsstonader.sak.vedtak.flytting.dto.OpphørFlyttingRequest
import no.nav.tilleggsstonader.sak.vedtak.flytting.dto.VedtaksperiodeFlyttingDto
import no.nav.tilleggsstonader.sak.vedtak.læremidler.dto.AvslagLæremidlerDto
import no.nav.tilleggsstonader.sak.vedtak.læremidler.dto.InnvilgelseLæremidlerRequest
import no.nav.tilleggsstonader.sak.vedtak.læremidler.dto.OpphørLæremidlerRequest
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.dto.AvslagPassAvBarnDto
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.dto.InnvilgelsePassAvBarnRequest
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.dto.OpphørPassAvBarnRequest
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.InnvilgelseReiseOppstartAvslutningHjemreiseTsoRequest
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.InnvilgelseReiseOppstartAvslutningHjemreiseTsrRequest
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.dto.AvslagReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.dto.InnvilgelseReiseTilSamlingTsoRequest
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.dto.InnvilgelseReiseTilSamlingTsrRequest
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.dto.OpphørReiseTilSamlingRequest
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.dto.BeslutteVedtakDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.LagreVilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.VilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.OpprettVilkårDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.VilkårsvurderingDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.ROAHTestUtil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseTilSamling.dto.LagreVilkårReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseTilSamling.dto.VilkårReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.SlettVikårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.VilkårperioderDto
import org.springframework.test.web.servlet.client.RestTestClient
import org.springframework.test.web.servlet.client.expectBody
import java.util.UUID

/**
 * `gjelderReiseOppstartAvslutningHjemreise()`-lignende hjelpefunksjon finnes ikke i det eksterne
 * kontrakter-felles-biblioteket ennå, så vi sjekker lokalt her i testkoden.
 */
private fun Stønadstype.gjelderReiseOppstartAvslutningHjemreise(): Boolean =
    this == Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO ||
        this == Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR

fun IntegrationTest.gjennomførInngangsvilkårSteg(
    testdataDsl: BehandlingTestdataDsl,
    behandlingId: BehandlingId,
): StegType {
    // Hentes ikke ut om man ikke trenger
    val vilkårperioder: VilkårperioderDto by lazy {
        kall.vilkårperiode.hentForBehandling(behandlingId).vilkårperioder
    }

    // Opprett aktiviteter
    testdataDsl.aktivitet.opprettScope
        .build(behandlingId)
        .forEach { lagreVilkårperiode ->
            kall.vilkårperiode
                .opprett(lagreVilkårperiode)
                .periode!!
                .id
        }

    // Oppretter målgrupper
    testdataDsl.målgruppe.opprettScope
        .build(behandlingId)
        .forEach { lagreVilkårperiode ->
            kall.vilkårperiode
                .opprett(lagreVilkårperiode)
                .periode!!
                .id
        }

    // Oppdater aktiviteter
    testdataDsl.aktivitet.update.forEach { upd ->
        val (vilkårperiodeId, lagreVilkårperiode) = upd(vilkårperioder.aktiviteter, behandlingId)
        kall.vilkårperiode.oppdater(
            vilkårperiodeId = vilkårperiodeId,
            lagreVilkårperiode = lagreVilkårperiode,
        )
    }

    // Slett aktiviteter
    testdataDsl.aktivitet.delete.forEach { del ->
        val idOgRequest: Pair<UUID, SlettVikårperiode> = del(vilkårperioder.aktiviteter)
        kall.vilkårperiode.apiRespons.slett(
            vilkårperiodeId = idOgRequest.first,
            slettVikårperiode = idOgRequest.second,
        )
    }

    // Oppdater målgruppeer
    testdataDsl.målgruppe.update.forEach { upd ->
        val (vilkårperiodeId, lagreVilkårperiode) = upd(vilkårperioder.målgrupper, behandlingId)
        kall.vilkårperiode.oppdater(
            vilkårperiodeId = vilkårperiodeId,
            lagreVilkårperiode = lagreVilkårperiode,
        )
    }

    // Slett målgruppeer
    testdataDsl.målgruppe.delete.forEach { del ->
        val idOgRequest: Pair<UUID, SlettVikårperiode> = del(vilkårperioder.målgrupper)
        kall.vilkårperiode.apiRespons.slett(
            vilkårperiodeId = idOgRequest.first,
            slettVikårperiode = idOgRequest.second,
        )
    }

    val nesteSteg =
        kall.steg
            .ferdigstill(
                behandlingId,
                StegController.FerdigstillStegRequest(
                    steg = StegType.INNGANGSVILKÅR,
                ),
            ).nesteSteg
    kjørTasksKlareForProsessering()

    return nesteSteg
}

fun IntegrationTest.gjennomførVilkårSteg(
    testdata: BehandlingTestdataDsl,
    behandlingId: BehandlingId,
    stønadstype: Stønadstype,
): StegType {
    val vilkårDagligReise: List<VilkårDagligReiseDto> by lazy {
        kall.vilkårDagligReise.hentVilkår(behandlingId)
    }

    val vilkårReiseTilSamling: List<VilkårReiseTilSamlingDto> by lazy {
        kall.vilkårReiseTilSamling.hentVilkår(behandlingId)
    }

    val vilkår: VilkårsvurderingDto by lazy {
        kall.vilkår.hentVilkår(behandlingId)
    }

    // Trenger kun hente ut om tilsyn-barn
    val barnIder: List<BarnId> =
        stønadstype
            .takeIf { it == Stønadstype.BARNETILSYN }
            ?.let { _ -> barnRepository.findByBehandlingId(behandlingId).map { it.id } }
            ?: emptyList()

    val aktiviteterForVilkår =
        kall.vilkårperiode
            .hentForBehandling(behandlingId)
            .vilkårperioder.aktiviteter
    // Reiser i ROAH krever et paraplyvilkår. Testdata får ett paraplyvilkår per aktivitet som dekker hele aktivitetsperioden.
    val paraplyPerAktivitet =
        mutableMapOf<VilkårperiodeGlobalId, VilkårGlobalId>()

    testdata.vilkår.opprettScope
        .build(
            behandlingId,
            barnIder,
            aktiviteter = aktiviteterForVilkår,
        ).forEach {
            if (stønadstype.gjelderDagligReise()) {
                kall.vilkårDagligReise.opprettVilkår(behandlingId, it as LagreVilkårDagligReiseDto)
            } else {
                if (stønadstype.gjelderReiseTilSamling()) {
                    kall.vilkårReiseTilSamling.opprettVilkår(behandlingId, it as LagreVilkårReiseTilSamlingDto)
                } else if (stønadstype.gjelderReiseOppstartAvslutningHjemreise()) {
                    val reise = it as LagreVilkårROAHReiseDto
                    val paraplyId =
                        paraplyPerAktivitet.getOrPut(reise.aktivitetId) {
                            val aktivitet = aktiviteterForVilkår.single { a -> a.globalId == reise.aktivitetId }
                            kall.vilkårReiseOppstartAvslutningHjemreise
                                .opprettParaplyvilkår(
                                    behandlingId,
                                    LagreVilkårMidlertidigBostedDto(
                                        fom = aktivitet.fom,
                                        tom = aktivitet.tom,
                                        aktivitetId = aktivitet.globalId,
                                        svar = ROAHTestUtil.oppfylteSvarMidlertidigBostedDto(),
                                        fakta =
                                            FaktaMidlertidigBostedDto(
                                                fraAdresse = "Adresse 1",
                                                tilAdresse = "Adresse 2",
                                                antallHjemreiserOrdinærKvote = 6,
                                                begrunnelseAntallHjemreiser = "Begrunnelse",
                                            ),
                                    ),
                                ).globalId!!
                        }
                    kall.vilkårReiseOppstartAvslutningHjemreise.opprettVilkår(
                        behandlingId,
                        reise.copy(parentVilkår = paraplyId),
                    )
                } else {
                    kall.vilkår.opprettVilkår(it as OpprettVilkårDto)
                }
            }
        }

    testdata.vilkår.opprettFlyttingScope
        .map { it(behandlingId) }
        .forEach { kall.vilkårFlytting.opprettVilkår(behandlingId, it) }

    if (stønadstype.gjelderDagligReise()) {
        val aktiviteter =
            kall.vilkårperiode
                .hentForBehandling(behandlingId)
                .vilkårperioder.aktiviteter
        testdata.vilkår.updateDagligReise
            .map { it(vilkårDagligReise, aktiviteter) }
            .forEach { (vilkårId, dto) -> kall.vilkårDagligReise.oppdaterVilkår(dto, vilkårId, behandlingId) }

        testdata.vilkår.deleteDagligReise
            .map { it(vilkårDagligReise) }
            .forEach { (vilkårId, dto) -> kall.vilkårDagligReise.slettVilkår(behandlingId, vilkårId, dto) }
    } else if (stønadstype.gjelderReiseTilSamling()) {
        testdata.vilkår.updateReiseTilSamling
            .map { it(vilkårReiseTilSamling) }
            .forEach { (vilkårId, dto) -> kall.vilkårReiseTilSamling.oppdaterVilkår(dto, vilkårId, behandlingId) }

        testdata.vilkår.deleteReiseTilSamling
            .map { it(vilkårReiseTilSamling) }
            .forEach { (vilkårId, dto) -> kall.vilkårReiseTilSamling.slettVilkår(behandlingId, vilkårId, dto) }
    } else if (stønadstype in setOf(Stønadstype.FLYTTING_TSO, Stønadstype.FLYTTING_TSR)) {
        testdata.vilkår.updateFlytting.forEach { oppdater ->
            val (vilkårId, dto) = oppdater(kall.vilkårFlytting.hentVilkår(behandlingId))
            kall.vilkårFlytting.oppdaterVilkår(dto, vilkårId, behandlingId)
        }
        testdata.vilkår.deleteFlytting.forEach { slett ->
            val (vilkårId, dto) = slett(kall.vilkårFlytting.hentVilkår(behandlingId))
            kall.vilkårFlytting.slettVilkår(behandlingId, vilkårId, dto)
        }
    } else {
        testdata.vilkår.update
            .map { it(vilkår) }
            .forEach { kall.vilkår.oppdaterVilkår(it) }

        testdata.vilkår.delete
            .map { it(vilkår) }
            .forEach { kall.vilkår.slettVilkår(it) }
    }

    val nesteSteg =
        kall.steg
            .ferdigstill(
                behandlingId,
                StegController.FerdigstillStegRequest(
                    steg = StegType.VILKÅR,
                ),
            ).nesteSteg

    kjørTasksKlareForProsessering()

    return nesteSteg
}

fun IntegrationTest.gjennomførBeregningSteg(
    behandlingId: BehandlingId,
    stønadstype: Stønadstype,
    opprettVedtak: OpprettVedtak = OpprettInnvilgelse(),
): StegType =
    gjennomførBeregningStegKall(behandlingId, stønadstype, opprettVedtak)
        .expectStatus()
        .isOk
        .expectBody<StegFerdigstiltResponse>()
        .returnResult()
        .responseBody!!
        .nesteSteg

fun IntegrationTest.gjennomførBeregningStegKall(
    behandlingId: BehandlingId,
    stønadstype: Stønadstype,
    opprettVedtak: OpprettVedtak = OpprettInnvilgelse(),
): RestTestClient.ResponseSpec =
    when (opprettVedtak) {
        is OpprettInnvilgelse -> {
            val vedtaksperioder =
                opprettVedtak.vedtaksperioder ?: kall.vedtak
                    .foreslåVedtaksperioder(behandlingId)
                    .map { it.tilVedtaksperiodeDto() }
            kall.vedtak.apiRespons
                .lagreInnvilgelse(
                    stønadstype = stønadstype,
                    behandlingId = behandlingId,
                    innvilgelseDto =
                        when (stønadstype) {
                            Stønadstype.BARNETILSYN -> InnvilgelsePassAvBarnRequest(vedtaksperioder = vedtaksperioder)
                            Stønadstype.LÆREMIDLER -> InnvilgelseLæremidlerRequest(vedtaksperioder = vedtaksperioder)
                            Stønadstype.BOUTGIFTER -> InnvilgelseBoutgifterRequest(vedtaksperioder = vedtaksperioder)
                            Stønadstype.DAGLIG_REISE_TSO -> InnvilgelseDagligReiseTsoRequest(vedtaksperioder = vedtaksperioder)
                            Stønadstype.DAGLIG_REISE_TSR ->
                                InnvilgelseDagligReiseTsrRequest(
                                    vedtaksperioder = vedtaksperioder.tilVedtaksperiodeTsrDto(),
                                )

                            Stønadstype.REISE_TIL_SAMLING_TSO ->
                                InnvilgelseReiseTilSamlingTsoRequest(
                                    vedtaksperioder = vedtaksperioder,
                                )
                            Stønadstype.REISE_TIL_SAMLING_TSR ->
                                InnvilgelseReiseTilSamlingTsrRequest(
                                    vedtaksperioder = vedtaksperioder.tilVedtaksperiodeTsrDto(),
                                )

                            Stønadstype.FLYTTING_TSO,
                            Stønadstype.FLYTTING_TSR,
                            ->
                                InnvilgelseFlyttingRequest(vedtaksperioder = vedtaksperioder.tilVedtaksperiodeFlyttingDto())
                            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO ->
                                InnvilgelseReiseOppstartAvslutningHjemreiseTsoRequest(
                                    vedtaksperioder = vedtaksperioder,
                                )
                            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR ->
                                InnvilgelseReiseOppstartAvslutningHjemreiseTsrRequest(
                                    vedtaksperioder = vedtaksperioder,
                                )
                        },
                )
        }

        is OpprettAvslag ->
            kall.vedtak.apiRespons
                .lagreVedtak(
                    stønadstype = stønadstype,
                    behandlingId = behandlingId,
                    typeVedtakPath = "avslag",
                    vedtakDto =
                        when (stønadstype) {
                            Stønadstype.BARNETILSYN ->
                                AvslagPassAvBarnDto(
                                    årsakerAvslag = listOf(ÅrsakAvslag.ANNET),
                                    begrunnelse = "begrunnelse",
                                )

                            Stønadstype.LÆREMIDLER ->
                                AvslagLæremidlerDto(
                                    årsakerAvslag = listOf(ÅrsakAvslag.ANNET),
                                    begrunnelse = "begrunnelse",
                                )

                            Stønadstype.BOUTGIFTER ->
                                AvslagBoutgifterDto(
                                    årsakerAvslag = listOf(ÅrsakAvslag.ANNET),
                                    begrunnelse = "begrunnelse",
                                )

                            Stønadstype.DAGLIG_REISE_TSO,
                            Stønadstype.DAGLIG_REISE_TSR,
                            ->
                                AvslagDagligReiseDto(
                                    årsakerAvslag = listOf(ÅrsakAvslag.ANNET),
                                    begrunnelse = "begrunnelse",
                                )

                            Stønadstype.REISE_TIL_SAMLING_TSO,
                            Stønadstype.REISE_TIL_SAMLING_TSR,
                            ->
                                AvslagReiseTilSamlingDto(
                                    årsakerAvslag = listOf(ÅrsakAvslag.ANNET),
                                    begrunnelse = "begrunnelse",
                                )
                            Stønadstype.FLYTTING_TSO,
                            Stønadstype.FLYTTING_TSR,
                            ->
                                AvslagFlyttingDto(
                                    årsakerAvslag = listOf(ÅrsakAvslag.ANNET),
                                    begrunnelse = "begrunnelse",
                                )
                            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
                            -> TODO("AvslagReiseOppstartAvslutningHjemreiseRequest")
                        },
                )

        is OpprettOpphør ->
            kall.vedtak.apiRespons
                .lagreOpphør(
                    stønadstype = stønadstype,
                    behandlingId = behandlingId,
                    opphørDto =
                        when (stønadstype) {
                            Stønadstype.BARNETILSYN ->
                                OpphørPassAvBarnRequest(
                                    årsakerOpphør = opprettVedtak.årsaker,
                                    begrunnelse = opprettVedtak.begrunnelse,
                                    opphørsdato = opprettVedtak.opphørsdato,
                                )

                            Stønadstype.LÆREMIDLER ->
                                OpphørLæremidlerRequest(
                                    årsakerOpphør = opprettVedtak.årsaker,
                                    begrunnelse = opprettVedtak.begrunnelse,
                                    opphørsdato = opprettVedtak.opphørsdato,
                                )

                            Stønadstype.BOUTGIFTER ->
                                OpphørBoutgifterRequest(
                                    årsakerOpphør = opprettVedtak.årsaker,
                                    begrunnelse = opprettVedtak.begrunnelse,
                                    opphørsdato = opprettVedtak.opphørsdato,
                                )

                            Stønadstype.DAGLIG_REISE_TSO, Stønadstype.DAGLIG_REISE_TSR ->
                                OpphørDagligReiseRequest(
                                    årsakerOpphør = opprettVedtak.årsaker,
                                    begrunnelse = opprettVedtak.begrunnelse,
                                    opphørsdato = opprettVedtak.opphørsdato,
                                )

                            Stønadstype.REISE_TIL_SAMLING_TSO,
                            Stønadstype.REISE_TIL_SAMLING_TSR,
                            ->
                                OpphørReiseTilSamlingRequest(
                                    årsakerOpphør = opprettVedtak.årsaker,
                                    begrunnelse = opprettVedtak.begrunnelse,
                                    opphørsdato = opprettVedtak.opphørsdato,
                                )
                            Stønadstype.FLYTTING_TSO,
                            Stønadstype.FLYTTING_TSR,
                            ->
                                OpphørFlyttingRequest(
                                    årsakerOpphør = opprettVedtak.årsaker,
                                    begrunnelse = opprettVedtak.begrunnelse,
                                    opphørsdato = opprettVedtak.opphørsdato,
                                )
                            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
                            -> TODO("OpphørReiseOppstartAvslutningHjemreiseRequest")
                        },
                )
    }

fun IntegrationTest.gjennomførRegistrerKjørelisteSteg(behandlingId: BehandlingId) =
    kall.steg.ferdigstill(behandlingId, StegController.FerdigstillStegRequest(StegType.REGISTRER_KJØRELISTE)).nesteSteg

fun IntegrationTest.gjennomførKjørelisteSteg(behandlingId: BehandlingId) =
    kall.steg.ferdigstill(behandlingId, StegController.FerdigstillStegRequest(StegType.KJØRELISTE)).nesteSteg

fun IntegrationTest.gjennomførKjørelisteStegKall(behandlingId: BehandlingId) =
    kall.steg.apiRespons.ferdigstill(behandlingId, StegController.FerdigstillStegRequest(StegType.KJØRELISTE))

fun IntegrationTest.gjennomførBeregningStegDagligReise(behandlingId: BehandlingId) =
    kall.steg.ferdigstill(behandlingId, StegController.FerdigstillStegRequest(StegType.BEREGNING)).nesteSteg

fun IntegrationTest.gjennomførSimuleringSteg(behandlingId: BehandlingId): StegType {
    val nesteSteg =
        kall.steg
            .ferdigstill(
                behandlingId,
                StegController.FerdigstillStegRequest(
                    steg = StegType.SIMULERING,
                ),
            ).nesteSteg

    kjørTasksKlareForProsessering()

    return nesteSteg
}

const val MINIMALT_BREV = """SAKSBEHANDLER_SIGNATUR - BREVDATO_PLACEHOLDER - BESLUTTER_SIGNATUR"""

fun IntegrationTest.gjennomførSendTilBeslutterSteg(behandlingId: BehandlingId): StegType {
    kall.brev.genererPdf(behandlingId, GenererPdfRequest(MINIMALT_BREV))
    kall.brevmottakere.hent(behandlingId)
    kall.totrinnskontroll.sendTilBeslutter(behandlingId)
    kjørTasksKlareForProsessering()

    // Send-til-beslutter kall returnerer egen body men steg skal alltid være BESLUTTE_VEDTAK om kallet er OK
    return StegType.BESLUTTE_VEDTAK
}

fun IntegrationTest.gjennomførBeslutteVedtakSteg(behandlingId: BehandlingId): StegType {
    medBrukercontext(bruker = "nissemor", roller = listOf(rolleConfig.beslutterRolle)) {
        tilordneÅpenBehandlingOppgaveForBehandling(behandlingId)
        kall.totrinnskontroll.beslutteVedtak(behandlingId, BeslutteVedtakDto(godkjent = true))
    }
    kjørTasksKlareForProsessering()

    // Beslutte-vedtak steg returnerer egen body men steg skal alltid være BEHANDLING_FERDIGSTILT om kallet er OK,
    // slik at gjennomførBehandlingsløp()-funksjon kan avslutte steg-gjennomføring
    return StegType.BEHANDLING_FERDIGSTILT
}

private fun List<VedtaksperiodeDto>.tilVedtaksperiodeFlyttingDto() =
    map { VedtaksperiodeFlyttingDto(id = it.id, fom = it.fom, tom = it.tom, målgruppeType = it.målgruppeType) }
