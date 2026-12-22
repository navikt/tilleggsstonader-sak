package no.nav.tilleggsstonader.sak.behandling.vent

import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.HenlagtÅrsak
import no.nav.tilleggsstonader.sak.behandling.dto.HenlagtDto
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegController
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.brev.GenererPdfRequest
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.integrasjonstest.BehandlingContext
import no.nav.tilleggsstonader.sak.integrasjonstest.MINIMALT_BREV
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectProblemDetail
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.tilordneÅpenBehandlingOppgaveForBehandling
import no.nav.tilleggsstonader.sak.integrasjonstest.gjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.integrasjonstest.gjennomførKjørelisteBehandling
import no.nav.tilleggsstonader.sak.integrasjonstest.opprettBehandlingOgGjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.integrasjonstest.opprettRevurderingOgGjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.integrasjonstest.sendInnKjøreliste
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørelisteService
import no.nav.tilleggsstonader.sak.util.KjørelisteSkjemaUtil.kjørelisteSkjema
import no.nav.tilleggsstonader.sak.util.KjørelisteUtil.KjørtDag
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørDagligReise
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.dto.BeslutteVedtakDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import java.time.LocalDate

class KjørelistePåVentIntegrationTest : CleanDatabaseIntegrationTest() {
    @Autowired
    lateinit var avklartKjørelisteService: AvklartKjørelisteService

    @Autowired
    lateinit var vedtakService: VedtakService

    private val fomUke1 = 5 januar 2026
    private val tomUke1 = 11 januar 2026
    private val fomUke2 = 12 januar 2026
    private val tomUke2 = 18 januar 2026

    @Test
    fun `skal hente inn kjøreliste fra henlagt behandling i revurdering med opphør og bevare vilkår`() {
        val context = opprettInnvilgetDagligReiseMedGjennomførtKjøreliste()
        val opphørsdato = 15 januar 2026
        // Endrer vilkår i revurderingen for å kontrollere at de ikke nullstilles når den tas av vent.
        val revurderingId =
            opprettRevurderingOgGjennomførBehandlingsløp(context.behandlingId, tilSteg = StegType.KJØRELISTE) {
                aktivitet { oppdaterEnesteAktivitet { copy(tom = opphørsdato.minusDays(1), begrunnelse = "Endret i revurderingen") } }
                vilkår { oppdaterDatoPåEnesteDagligeReise(fomUke1, opphørsdato.minusDays(1)) }
                vedtak { opphør(opphørsdato = opphørsdato) }
            }
        val behandlingFør = testoppsettService.hentBehandling(revurderingId)
        val vilkårFør = kall.vilkårDagligReise.hentVilkår(revurderingId)
        val vilkårperioderFør = kall.vilkårperiode.hentForBehandling(revurderingId)
        val vedtakFør = vedtakService.hentVedtak(revurderingId)

        // Sender inn ny kjøreliste, setter revurderingen på vent og henlegger kjørelistebehandlingen.
        val henlagtKjørelisteId =
            henleggNyKjørelisteMensRevurderingErPåVent(
                context,
                revurderingId,
                listOf(KjørtDag(fomUke2), KjørtDag(16 januar 2026)),
            )
        val innsendtKjørelisteId =
            avklartKjørelisteService.hentAvklarteUkerForBehandling(henlagtKjørelisteId).single { it.fom == fomUke2 }.kjørelisteId
        assertThat(kall.settPaVent.kanTaAvVent(revurderingId).resultat)
            .isEqualTo(KanTaAvVentStatus.OK)

        // Tar revurderingen av vent igjen. Backend skal kreve ny vedtakslagring, men bevare vilkårene.
        kall.settPaVent.taAvVent(revurderingId, TaAvVentDto(settBehandlingStatusTil = BehandlingStatus.FATTER_VEDTAK))

        val behandlingEtter = testoppsettService.hentBehandling(revurderingId)
        assertThat(behandlingEtter.status).isEqualTo(BehandlingStatus.UTREDES)
        assertThat(behandlingEtter.steg).isEqualTo(StegType.BEREGNE_YTELSE)
        assertThat(behandlingEtter.forrigeIverksatteBehandlingId).isEqualTo(behandlingFør.forrigeIverksatteBehandlingId)
        assertThat(kall.vilkårDagligReise.hentVilkår(revurderingId)).isEqualTo(vilkårFør)
        assertThat(kall.vilkårperiode.hentForBehandling(revurderingId)).isEqualTo(vilkårperioderFør)
        assertThat(vedtakService.hentVedtak(revurderingId)).isEqualTo(vedtakFør)
        kall.steg.apiRespons
            .ferdigstill(revurderingId, StegController.FerdigstillStegRequest(StegType.KJØRELISTE))
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "Steget KJØRELISTE kan derfor ikke ferdigstilles")

        // Lagrer opphørsvedtaket på nytt og henter inn kjøring før opphørsdatoen.
        gjennomførBehandlingsløp(revurderingId, context.ident, tilSteg = StegType.KJØRELISTE) {
            vedtak { opphør(opphørsdato = opphørsdato) }
        }
        val avklarteUkerEtterFørsteLagring = avklartKjørelisteService.hentAvklarteUkerForBehandling(revurderingId)
        val nyUkeEtterFørsteLagring = avklarteUkerEtterFørsteLagring.single { it.kjørelisteId == innsendtKjørelisteId }
        assertThat(avklarteUkerEtterFørsteLagring).hasSize(2)
        assertThat(nyUkeEtterFørsteLagring.dager.map { it.dato }).contains(fomUke2)
        assertThat(nyUkeEtterFørsteLagring.dager.map { it.dato }).allMatch { it < opphørsdato }

        // En ny vent/av vent-runde uten ny henlegging skal ikke flytte behandlingen tilbake.
        settPåVent(revurderingId)
        assertThat(kall.settPaVent.kanTaAvVent(revurderingId).resultat).isEqualTo(KanTaAvVentStatus.OK)
        kall.settPaVent.taAvVent(revurderingId, TaAvVentDto())
        assertThat(testoppsettService.hentBehandling(revurderingId).steg).isEqualTo(StegType.KJØRELISTE)

        // Lagrer vedtaket enda en gang for å kontrollere at innhentingen tåler gjentatt lagring uten duplikater.
        kall.steg.reset(revurderingId, StegController.ResetStegRequest(StegType.BEREGNE_YTELSE))
        gjennomførBehandlingsløp(revurderingId, context.ident, tilSteg = StegType.KJØRELISTE) {
            vedtak { opphør(opphørsdato = opphørsdato) }
        }
        val avklarteUkerEtterAndreLagring = avklartKjørelisteService.hentAvklarteUkerForBehandling(revurderingId)
        val nyUkeEtterAndreLagring = avklarteUkerEtterAndreLagring.single { it.kjørelisteId == innsendtKjørelisteId }
        assertThat(avklarteUkerEtterAndreLagring).hasSize(2)
        assertThat(nyUkeEtterAndreLagring.dager.map { it.dato }).contains(fomUke2)
        assertThat(nyUkeEtterAndreLagring.dager.map { it.dato }).allMatch { it < opphørsdato }

        settPåVent(revurderingId)
        assertThat(kall.settPaVent.kanTaAvVent(revurderingId).resultat).isEqualTo(KanTaAvVentStatus.OK)
        kall.settPaVent.taAvVent(revurderingId, TaAvVentDto())
        assertThat(testoppsettService.hentBehandling(revurderingId).steg).isEqualTo(StegType.KJØRELISTE)

        // Beregner og fullfører revurderingen med den innhentede kjøringen.
        gjennomførBehandlingsløp(revurderingId, context.ident, tilSteg = StegType.SEND_TIL_BESLUTTER) {}
        val beregnedeDager =
            vedtakService
                .hentVedtak<InnvilgelseEllerOpphørDagligReise>(revurderingId)
                .data.beregningsresultat.privatBil!!
                .reiser
                .flatMap { it.perioder }
                .flatMap { it.grunnlag.dager }
        assertThat(beregnedeDager.map { it.dato }).containsOnlyOnce(fomUke2)
        assertThat(beregnedeDager.map { it.dato }).doesNotContain(16 januar 2026)
        assertThat(beregnedeDager.map { it.dato }).allMatch { it < opphørsdato }
        gjennomførBehandlingsløp(revurderingId, context.ident) {}
        assertThat(testoppsettService.hentBehandling(revurderingId).status).isEqualTo(BehandlingStatus.FERDIGSTILT)
    }

    @Test
    fun `kjørelistebehandling nr 2 settes på vent og tas deretter automatisk ta av vent når kjøreliste 1 ferdigstilles`() {
        testBrukerkontekst =
            TestBrukerKontekst(
                defaultBruker = "julenissen",
                defaultRoller = listOf(rolleConfig.beslutterRolle),
            )

        val context =
            opprettBehandlingOgGjennomførBehandlingsløp(stønadstype = Stønadstype.DAGLIG_REISE_TSO) {
                defaultDagligReisePrivatBilTsoTestdata(fomUke1, tomUke2)
                sendInnKjøreliste {
                    periode = Datoperiode(fomUke1, tomUke1)
                    kjørteDager = listOf(KjørtDag(dato = 5 januar 2026, parkeringsutgift = 50))
                }
            }

        val fagsakId = testoppsettService.hentBehandling(context.behandlingId).fagsakId
        val kjørelisteBehandling1 =
            testoppsettService.hentBehandlinger(fagsakId).single { it.type == BehandlingType.KJØRELISTE }

        // Påbegynt behandling skal ikke gjenbrukes når ny kjøreliste kommer inn
        tilordneÅpenBehandlingOppgaveForBehandling(kjørelisteBehandling1.id)
        sendInnNyKjørelisteSomSettesIKø(context.ident)

        // Verifiser kjøreliste 2 er satt på vent
        val kjørelisteBehandling2 =
            testoppsettService
                .hentBehandlinger(fagsakId)
                .single { it.type == BehandlingType.KJØRELISTE && it.status == BehandlingStatus.SATT_PÅ_VENT }

        // Gjennomfører første kjørelistebehandling
        gjennomførKjørelisteBehandling(kjørelisteBehandling1)

        // Ny kjørelistebehandling skal nå ha blitt automatisk tatt av vent
        val nullstiltKjørelisteBehandling2 = testoppsettService.hentBehandling(kjørelisteBehandling2.id)

        tilordneÅpenBehandlingOppgaveForBehandling(kjørelisteBehandling2.id)
        assertThat(nullstiltKjørelisteBehandling2.forrigeIverksatteBehandlingId).isEqualTo(kjørelisteBehandling1.id)
        assertThat(nullstiltKjørelisteBehandling2.type).isEqualTo(BehandlingType.KJØRELISTE)
        assertThat(nullstiltKjørelisteBehandling2.steg).isEqualTo(StegType.KJØRELISTE)
        assertThat(nullstiltKjørelisteBehandling2.status).isEqualTo(BehandlingStatus.OPPRETTET)
    }

    @Test
    fun `skal hindre send til beslutter når det finnes åpen kjørelistebehandling`() {
        val context = opprettInnvilgetDagligReiseMedGjennomførtKjøreliste()
        val revurderingId =
            opprettRevurderingOgGjennomførBehandlingsløp(
                fraBehandlingId = context.behandlingId,
                tilSteg = StegType.SEND_TIL_BESLUTTER,
            ) {
                vedtak { opphør(opphørsdato = fomUke2) }
            }

        sendInnNyKjørelisteSomSettesIKø(context.ident)

        kall.brev.genererPdf(revurderingId, GenererPdfRequest(MINIMALT_BREV))
        kall.brevmottakere.hent(revurderingId)
        kall.totrinnskontroll.apiRespons
            .sendTilBeslutter(revurderingId)
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "Det finnes en åpen kjørelistebehandling")
    }

    @Test
    fun `skal hindre beslutte vedtak når det finnes åpen kjørelistebehandling`() {
        val context = opprettInnvilgetDagligReiseMedGjennomførtKjøreliste()
        val revurderingId =
            opprettRevurderingOgGjennomførBehandlingsløp(
                fraBehandlingId = context.behandlingId,
                tilSteg = StegType.BESLUTTE_VEDTAK,
            ) {
                vedtak { opphør(opphørsdato = fomUke2) }
            }

        sendInnNyKjørelisteSomSettesIKø(context.ident)

        medBrukercontext(bruker = "nissemor", roller = listOf(rolleConfig.beslutterRolle)) {
            tilordneÅpenBehandlingOppgaveForBehandling(revurderingId)
            kall.totrinnskontroll.apiRespons
                .beslutteVedtak(revurderingId, BeslutteVedtakDto(godkjent = true))
                .expectProblemDetail(HttpStatus.BAD_REQUEST, "Det finnes en åpen kjørelistebehandling")
        }
    }

    private fun opprettInnvilgetDagligReiseMedGjennomførtKjøreliste(): BehandlingContext {
        val context =
            opprettBehandlingOgGjennomførBehandlingsløp(stønadstype = Stønadstype.DAGLIG_REISE_TSO) {
                defaultDagligReisePrivatBilTsoTestdata(fomUke1, tomUke2)
                sendInnKjøreliste {
                    periode = Datoperiode(fomUke1, tomUke1)
                    kjørteDager = listOf(KjørtDag(dato = 5 januar 2026, parkeringsutgift = 50))
                }
            }
        val fagsakId = testoppsettService.hentBehandling(context.behandlingId).fagsakId
        val kjørelisteBehandling =
            testoppsettService.hentBehandlinger(fagsakId).single { it.type == BehandlingType.KJØRELISTE }
        gjennomførKjørelisteBehandling(kjørelisteBehandling)
        testoppsettService.settAndelerTilOkForBehandling(context.behandlingId)
        testoppsettService.settAndelerTilOkForBehandling(kjørelisteBehandling.id)
        return context
    }

    private fun settPåVent(behandlingId: BehandlingId) {
        kall.settPaVent.settPaVent(
            behandlingId,
            SettPåVentDto(
                årsaker = listOf(ÅrsakSettPåVent.BEHANDLE_KJØRELISTE_PÅ_VENT),
                frist = LocalDate.now().plusDays(3),
                kommentar = null,
                beholdOppgave = true,
            ),
        )
    }

    private fun henleggNyKjørelisteMensRevurderingErPåVent(
        context: BehandlingContext,
        revurderingId: BehandlingId,
        kjørteDager: List<KjørtDag> = listOf(KjørtDag(fomUke2)),
    ): BehandlingId {
        sendInnNyKjørelisteSomSettesIKø(context.ident, kjørteDager)
        settPåVent(revurderingId)
        assertThat(kall.settPaVent.kanTaAvVent(revurderingId).resultat).isEqualTo(KanTaAvVentStatus.OK)
        val kjørelistebehandling =
            testoppsettService
                .hentBehandlinger(context.fagsakId)
                .single { it.type == BehandlingType.KJØRELISTE && it.status == BehandlingStatus.SATT_PÅ_VENT }
        tilordneÅpenBehandlingOppgaveForBehandling(kjørelistebehandling.id)
        // Tar kjørelistebehandlingen av vent. Revurderingen er blokkert frem til henlegging.
        kall.settPaVent.taAvVent(kjørelistebehandling.id, TaAvVentDto())
        assertThat(kall.settPaVent.kanTaAvVent(revurderingId).resultat)
            .isEqualTo(KanTaAvVentStatus.ANNEN_AKTIV_BEHANDLING_PÅ_FAGSAKEN)
        kall.behandling.henlegg(kjørelistebehandling.id, HenlagtDto(HenlagtÅrsak.ANNET, "Behandles i revurderingen"))
        return kjørelistebehandling.id
    }

    private fun sendInnNyKjørelisteSomSettesIKø(
        ident: String,
        kjørteDager: List<KjørtDag> = listOf(KjørtDag(dato = fomUke2, parkeringsutgift = 50)),
    ) {
        val reiseId =
            kall.privatBil
                .hentRammevedtak(ident)
                .first()
                .reiseId
        sendInnKjøreliste(
            kjørelisteSkjema(
                reiseId = reiseId,
                periode = Datoperiode(fomUke2, tomUke2),
                dagerKjørt = kjørteDager,
            ),
            ident = ident,
        )
    }
}
