package no.nav.tilleggsstonader.sak.integrasjonstest

import io.mockk.every
import no.nav.tilleggsstonader.kontrakter.felles.JsonMapperProvider.jsonMapper
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.journalpost.Dokumentvariantformat
import no.nav.tilleggsstonader.kontrakter.journalpost.Journalpost
import no.nav.tilleggsstonader.libs.test.fnr.FnrGenerator
import no.nav.tilleggsstonader.sak.IntegrationTest
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingÅrsak
import no.nav.tilleggsstonader.sak.behandling.domain.HenlagtÅrsak
import no.nav.tilleggsstonader.sak.behandling.dto.BehandlingDto
import no.nav.tilleggsstonader.sak.behandling.dto.HenlagtDto
import no.nav.tilleggsstonader.sak.behandling.dto.OpprettBehandlingDto
import no.nav.tilleggsstonader.sak.behandling.opprettelse.ForenkletBehandlingstype
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FagsakId
import no.nav.tilleggsstonader.sak.infrastruktur.mocks.PdlClientMockConfig
import no.nav.tilleggsstonader.sak.integrasjonstest.dsl.BehandlingTestdataDsl
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.tasks.kjørTasksKlareForProsessering
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.tasks.kjørTasksKlareForProsesseringTilIngenTasksIgjen
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.tilordneÅpenBehandlingOppgaveForBehandling
import no.nav.tilleggsstonader.sak.integrasjonstest.mockStrukturertSøknadForJournalpost
import no.nav.tilleggsstonader.sak.integrasjonstest.testdata.defaultJournalpost
import no.nav.tilleggsstonader.sak.integrasjonstest.testdata.journalpostSøknadForStønadstype
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelsePerioderUtil.ytelsePerioderDtoAAP
import no.nav.tilleggsstonader.sak.util.SøknadBoutgifterUtil.søknadBoutgifter
import no.nav.tilleggsstonader.sak.util.SøknadDagligReiseUtil.søknadDagligReise
import no.nav.tilleggsstonader.sak.util.SøknadFlyttingUtil.søknadFlytting
import no.nav.tilleggsstonader.sak.util.SøknadROAHUtil.søknadROAH
import no.nav.tilleggsstonader.sak.util.SøknadReiseTilSamlingUtil.søknadReiseTilSamling
import no.nav.tilleggsstonader.sak.util.SøknadUtil.barnMedBarnepass
import no.nav.tilleggsstonader.sak.util.SøknadUtil.søknadskjemaLæremidler
import no.nav.tilleggsstonader.sak.util.SøknadUtil.søknadskjemaPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.domain.ÅrsakOpphør
import no.nav.tilleggsstonader.sak.vedtak.dto.VedtaksperiodeDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReisePrivatBilDto
import java.time.LocalDate

data class BehandlingContext(
    val behandlingId: BehandlingId,
    val fagsakId: FagsakId,
    val ident: String,
)

/**
 * Gjennomfører en behandling fra journalpost og helt til et gitt steg.
 *
 * Kan bruke [testdataProvider] til å modifisere aktiviteter, målgruppe, vilkår og vedtaksresultatet
 *
 * [stønadstype] Oppretter journalpost med brevkode tilhørende stønadstype som brukes til å opprette fagsak
 * [tilSteg] I hvilket steg behandlingen skal ende opp. Som default blir den ferdigstilt.
 * [ident] Bruker-ident på journalposten. Sak skal opprettes på denne brukeren
 *
 */
fun IntegrationTest.opprettBehandlingOgGjennomførBehandlingsløp(
    stønadstype: Stønadstype,
    tilSteg: StegType = StegType.BEHANDLING_FERDIGSTILT,
    ident: String = FnrGenerator.generer(),
    testdataProvider: BehandlingTestdataDsl.() -> Unit,
): BehandlingContext {
    val behandling = opprettSøknadOgSendInnPåBruker(stønadstype, ident)
    gjennomførBehandlingsløp(
        behandlingId = behandling.id,
        ident = ident,
        tilSteg = tilSteg,
        testdataProvider = testdataProvider,
    )

    return BehandlingContext(
        behandlingId = behandling.id,
        fagsakId = behandling.fagsakId,
        ident = ident,
    )
}

fun IntegrationTest.opprettSøknadOgSendInnPåBruker(
    stønadstype: Stønadstype,
    ident: String,
): Behandling {
    val journalpostSøknadForStønadstype = journalpostSøknadForStønadstype(stønadstype, ident)
    mockStrukturertSøknadForJournalpost(journalpostSøknadForStønadstype, stønadstype)
    return håndterSøknadService.håndterSøknad(journalpostSøknadForStønadstype)!!
}

private fun IntegrationTest.mockStrukturertSøknadForJournalpost(
    journalpost: Journalpost,
    stønadstype: Stønadstype,
) {
    if (
        stønadstype == Stønadstype.DAGLIG_REISE_TSO ||
        stønadstype == Stønadstype.REISE_TIL_SAMLING_TSO ||
        stønadstype == Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO
    ) {
        // Samme søknad for TSO og TSR, rutes ved sjekk på ytelser i HåndterSøknadService
        every { ytelseClient.hentYtelser(any()) } returns ytelsePerioderDtoAAP()
    }
    every {
        journalpostClient.hentDokument(
            journalpost.journalpostId,
            journalpost.dokumenter?.single()!!.dokumentInfoId,
            Dokumentvariantformat.ORIGINAL,
        )
    } returns jsonMapper.writeValueAsBytes(søknadForStønadstype(stønadstype, ident = journalpost.bruker!!.id))
}

private fun søknadForStønadstype(
    stønadstype: Stønadstype,
    ident: String,
) = when (stønadstype) {
    Stønadstype.BARNETILSYN ->
        søknadskjemaPassAvBarn(
            ident = ident,
            barnMedBarnepass = listOf(barnMedBarnepass(ident = PdlClientMockConfig.BARN_FNR)),
        )

    Stønadstype.LÆREMIDLER -> søknadskjemaLæremidler(ident = ident)
    Stønadstype.BOUTGIFTER -> søknadBoutgifter(ident = ident)
    Stønadstype.DAGLIG_REISE_TSO,
    Stønadstype.DAGLIG_REISE_TSR,
    -> søknadDagligReise(ident = ident)

    Stønadstype.REISE_TIL_SAMLING_TSO,
    Stønadstype.REISE_TIL_SAMLING_TSR,
    -> søknadReiseTilSamling(ident = ident)

    Stønadstype.FLYTTING_TSO,
    Stønadstype.FLYTTING_TSR,
    -> søknadFlytting(ident = ident)

    Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
    Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
    -> søknadROAH(ident = ident)
    Stønadstype.REISE_ARBEID -> error("Testsøknad er ikke støttet for reise for å komme i arbeid")
}

fun IntegrationTest.gjennomførBehandlingsløp(
    behandlingId: BehandlingId,
    ident: String,
    tilSteg: StegType = StegType.BEHANDLING_FERDIGSTILT,
    testdataProvider: BehandlingTestdataDsl.() -> Unit,
) {
    // Oppretter grunnlagsdata
    val behandling = kall.behandling.hent(behandlingId)

    // Oppretter vilkårperiode grunnlag
    kall.vilkårperiode.hentForBehandling(behandlingId)

    // Oppretter oppgave
    kjørTasksKlareForProsessering()

    tilordneÅpenBehandlingOppgaveForBehandling(behandlingId)

    val testdata = BehandlingTestdataDsl.build(testdataProvider)

    var nesteSteg = behandling.steg
    while (nesteSteg != tilSteg) {
        nesteSteg = utførStegOgReturnerNesteSteg(nesteSteg, behandling, testdata)
    }

    // Ferdigstiller behandling
    kjørTasksKlareForProsesseringTilIngenTasksIgjen()

    val reiserMedPrivatBil by lazy {
        kall.vilkårDagligReise.hentVilkår(behandlingId).filter { it.fakta is FaktaDagligReisePrivatBilDto }
    }

    testdata.kjørelisterTilInnsending.forEach {
        val kjøreliste = it.build(reiserMedPrivatBil)
        sendInnKjøreliste(kjøreliste, ident)
    }
}

fun IntegrationTest.utførStegOgReturnerNesteSteg(
    steg: StegType,
    behandling: BehandlingDto,
    testdata: BehandlingTestdataDsl = BehandlingTestdataDsl.utenData(),
): StegType =
    when (steg) {
        StegType.INNGANGSVILKÅR -> gjennomførInngangsvilkårSteg(testdata, behandling.id)
        StegType.VILKÅR -> gjennomførVilkårSteg(testdata, behandling.id, behandling.stønadstype)
        StegType.BEREGNE_YTELSE -> gjennomførBeregningSteg(behandling.id, behandling.stønadstype, testdata.vedtak.vedtak)
        StegType.REGISTRER_KJØRELISTE -> gjennomførRegistrerKjørelisteSteg(behandling.id)
        StegType.KJØRELISTE -> gjennomførKjørelisteSteg(behandling.id)
        StegType.BEREGNING -> gjennomførBeregningStegDagligReise(behandling.id)
        StegType.SIMULERING -> gjennomførSimuleringSteg(behandling.id)
        StegType.SEND_TIL_BESLUTTER -> gjennomførSendTilBeslutterSteg(behandling.id)
        StegType.BESLUTTE_VEDTAK -> gjennomførBeslutteVedtakSteg(behandling.id)
        StegType.FULLFØR_KJØRELISTE,
        StegType.JOURNALFØR_OG_DISTRIBUER_VEDTAKSBREV,
        StegType.FERDIGSTILLE_BEHANDLING,
        StegType.BEHANDLING_FERDIGSTILT,
        -> error("$steg kan ikke gjennomføres gjennom api-kall")
    }

fun IntegrationTest.opprettRevurdering(opprettBehandlingDto: OpprettBehandlingDto): BehandlingId {
    val behandlingId = kall.behandling.opprettRevurdering(opprettBehandlingDto)

    // Oppretter grunnlagsdata
    kall.behandling.hent(behandlingId)

    // Oppretter oppgave
    kjørTasksKlareForProsessering()

    tilordneÅpenBehandlingOppgaveForBehandling(behandlingId)

    return behandlingId
}

fun IntegrationTest.opprettRevurderingOgGjennomførBehandlingsløp(
    fraBehandlingId: BehandlingId,
    tilSteg: StegType = StegType.BEHANDLING_FERDIGSTILT,
    testdataProvider: BehandlingTestdataDsl.() -> Unit,
): BehandlingId {
    val behandling = kall.behandling.hent(fraBehandlingId)
    return opprettRevurderingOgGjennomførBehandlingsløp(
        opprettBehandlingDto =
            OpprettBehandlingDto(
                fagsakId = behandling.fagsakId,
                årsak = BehandlingÅrsak.SØKNAD,
                kravMottatt = LocalDate.now(),
                årsakMetadata = null,
                forenkletBehandlingstype = ForenkletBehandlingstype.ORDINAER_BEHANDLING,
            ),
        tilSteg = tilSteg,
        testdataProvider = testdataProvider,
    )
}

fun IntegrationTest.opprettRevurderingOgGjennomførBehandlingsløp(
    opprettBehandlingDto: OpprettBehandlingDto,
    tilSteg: StegType = StegType.BEHANDLING_FERDIGSTILT,
    testdataProvider: BehandlingTestdataDsl.() -> Unit,
): BehandlingId {
    val revurderingId = opprettRevurdering(opprettBehandlingDto)
    gjennomførBehandlingsløp(
        behandlingId = revurderingId,
        ident = testoppsettService.hentPersonidentForBehandlingId(revurderingId),
        tilSteg = tilSteg,
        testdataProvider = testdataProvider,
    )
    return revurderingId
}

fun IntegrationTest.gjennomførHenleggelse(fraJournalpost: Journalpost = defaultJournalpost): BehandlingId {
    val behandlingId = håndterSøknadService.håndterSøknad(fraJournalpost)!!.id

    // Oppretter grunnlagsdata
    kall.behandling.hent(behandlingId)

    // Oppretter oppgave
    kjørTasksKlareForProsessering()

    tilordneÅpenBehandlingOppgaveForBehandling(behandlingId)

    kall.behandling.henlegg(
        behandlingId,
        HenlagtDto(
            årsak = HenlagtÅrsak.FEILREGISTRERT,
            begrunnelse = "begrunnelse for henleggelse",
        ),
    )
    kjørTasksKlareForProsesseringTilIngenTasksIgjen()

    return behandlingId
}

sealed interface OpprettVedtak

data class OpprettInnvilgelse(
    val vedtaksperioder: List<VedtaksperiodeDto>? = null,
) : OpprettVedtak

data object OpprettAvslag : OpprettVedtak

data class OpprettOpphør(
    val årsaker: List<ÅrsakOpphør> = listOf(ÅrsakOpphør.ANNET),
    val begrunnelse: String = "annet",
    val opphørsdato: LocalDate,
) : OpprettVedtak
