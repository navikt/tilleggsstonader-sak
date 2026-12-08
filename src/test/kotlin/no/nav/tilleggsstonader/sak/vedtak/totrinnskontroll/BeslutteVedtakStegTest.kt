package no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.familie.prosessering.domene.Task
import no.nav.familie.prosessering.internal.TaskService
import no.nav.tilleggsstonader.kontrakter.felles.JsonMapperProvider.jsonMapper
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.test.assertions.catchThrowableOfType
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingKategori
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingÅrsak
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.FerdigstillBehandlingTask
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.brev.kjørelistebrev.KjørelisteBehandlingBrevService
import no.nav.tilleggsstonader.sak.brev.vedtaksbrev.BrevService
import no.nav.tilleggsstonader.sak.brev.vedtaksbrev.JournalførVedtaksbrevTask
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.fagsak.domain.PersonIdent
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FagsakId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Fil
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveDomain
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.Oppgavestatus
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.tasks.FerdigstillOppgaveTask
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.tasks.OpprettOppgaveTask
import no.nav.tilleggsstonader.sak.privatbil.FullførKjørelistebehandlingService
import no.nav.tilleggsstonader.sak.utbetaling.iverksetting.IverksettService
import no.nav.tilleggsstonader.sak.util.BrukerContextUtil.clearBrukerContext
import no.nav.tilleggsstonader.sak.util.BrukerContextUtil.mockBrukerContext
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.dto.BeslutteVedtakDto
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.dto.ÅrsakUnderkjent
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.readValue
import java.util.Properties
import java.util.UUID

class BeslutteVedtakStegTest {
    private val taskService = mockk<TaskService>()
    private val fagsakService = mockk<FagsakService>()
    private val totrinnskontrollService = mockk<TotrinnskontrollService>(relaxed = true)
    private val oppgaveService = mockk<OppgaveService>()
    private val vedtakService = mockk<VedtakService>()
    private val brevService = mockk<BrevService>()
    private val behandlingService = mockk<BehandlingService>()
    private val iverksettService = mockk<IverksettService>(relaxed = true)
    private val fullførKjørelistebehandlingService = mockk<FullførKjørelistebehandlingService>(relaxed = true)
    private val kjørelisteBehandlingBrevService = mockk<KjørelisteBehandlingBrevService>(relaxed = true)

    private val beslutteVedtakSteg =
        BeslutteVedtakSteg(
            taskService = taskService,
            fagsakService = fagsakService,
            oppgaveService = oppgaveService,
            totrinnskontrollService = totrinnskontrollService,
            behandlingService = behandlingService,
            vedtakService = vedtakService,
            brevService = brevService,
            iverksettService = iverksettService,
            fullførKjørelistebehandlingService = fullførKjørelistebehandlingService,
            kjørelisteBehandlingBrevService = kjørelisteBehandlingBrevService,
        )

    private val innloggetBeslutter = "sign2"

    private val fagsak =
        fagsak(
            stønadstype = Stønadstype.BARNETILSYN,
            identer = setOf(PersonIdent(ident = "12345678901")),
        )
    private val behandlingId = BehandlingId.random()

    private val oppgave =
        OppgaveDomain(
            id = UUID.randomUUID(),
            behandlingId = behandlingId,
            tilbakekrevingBehandlingId = null,
            gsakOppgaveId = 123L,
            type = Oppgavetype.BehandleSak,
            status = Oppgavestatus.ÅPEN,
            tilordnetSaksbehandler = null,
            tildeltEnhetsnummer = "1234",
            enhetsmappeId = null,
        )
    private lateinit var taskSlot: MutableList<Task>

    @BeforeEach
    internal fun setUp() {
        mockBrukerContext(innloggetBeslutter)
        taskSlot = mutableListOf()
        every { fagsakService.hentAktivIdent(any()) } returns fagsak.hentAktivIdent()
        every { fagsakService.fagsakMedOppdatertPersonIdent(any() as FagsakId) } returns fagsak
        every { taskService.save(capture(taskSlot)) } returns Task("", "", Properties())
        every { oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(any(), any()) } returns oppgave
        // every { iverksettingDtoMapper.tilDto(any(), any()) } returns mockk()
        // every { iverksett.iverksett(any(), any()) } just Runs
        // every { iverksett.iverksettUtenBrev(any()) } just Runs
        every { vedtakService.hentVedtaksresultat(any()) } returns TypeVedtak.INNVILGELSE
        // every { vedtaksresultatService.oppdaterBeslutter(any(), any()) } just Runs
        every { behandlingService.oppdaterResultatPåBehandling(any(), any()) } answers {
            behandling(fagsak, id = behandlingId, resultat = secondArg())
        }
    }

    @AfterEach
    internal fun tearDown() {
        clearBrukerContext()
    }

    @Test
    internal fun `skal opprette iverksettMotOppdragTask etter beslutte vedtak hvis godkjent`() {
        every { brevService.lagEndeligBeslutterbrev(any()) } returns Fil("123".toByteArray())

        val nesteSteg = utførTotrinnskontroll(godkjent = true)

        assertThat(nesteSteg).isEqualTo(StegType.JOURNALFØR_OG_DISTRIBUER_VEDTAKSBREV)
        assertHarOpprettetTaskerAvType(FerdigstillOppgaveTask.TYPE, JournalførVedtaksbrevTask.TYPE)

        verify(exactly = 1) { iverksettService.iverksettBehandlingFørsteGang(behandlingId) }
        verify(exactly = 1) { brevService.lagEndeligBeslutterbrev(any()) }
        verify(exactly = 1) {
            behandlingService.oppdaterResultatPåBehandling(
                behandlingId,
                BehandlingResultat.INNVILGET,
            )
        }
    }

    @Test
    internal fun `skal opprette opprettBehandleUnderkjentVedtakOppgave etter beslutte vedtak hvis underkjent`() {
        val nesteSteg =
            utførTotrinnskontroll(
                godkjent = false,
                begrunnelse = "begrunnelse",
                årsakerUnderkjent = listOf(ÅrsakUnderkjent.VEDTAKSBREV),
            )

        val taskData = jsonMapper.readValue<OpprettOppgaveTask.OpprettOppgaveTaskData>(taskSlot[1].payload)

        assertThat(nesteSteg).isEqualTo(StegType.SEND_TIL_BESLUTTER)
        assertHarOpprettetTaskerAvType(FerdigstillOppgaveTask.TYPE, OpprettOppgaveTask.TYPE)
        assertThat(taskData.oppgave.oppgavetype).isEqualTo(Oppgavetype.BehandleUnderkjentVedtak)

        verify(exactly = 0) { iverksettService.iverksettBehandlingFørsteGang(any()) }
        verify(exactly = 0) { brevService.lagEndeligBeslutterbrev(any()) }
    }

    @Test
    fun `skal ikke sende brev dersom behandlingsårsak er korrigering uten brev`() {
        val nesteSteg =
            utførTotrinnskontroll(
                godkjent = true,
                saksbehandling = saksbehandling(årsak = BehandlingÅrsak.KORRIGERING_UTEN_BREV),
            )

        assertThat(nesteSteg).isEqualTo(StegType.FERDIGSTILLE_BEHANDLING)
        assertHarOpprettetTaskerAvType(FerdigstillOppgaveTask.TYPE, FerdigstillBehandlingTask.TYPE)
        verify(exactly = 0) { brevService.lagEndeligBeslutterbrev(any()) }
        verify(exactly = 1) { iverksettService.iverksettBehandlingFørsteGang(any()) }
    }

    @Test
    internal fun `Skal kaste feil når behandling allerede er iverksatt `() {
        val behandling =
            behandling(fagsak, BehandlingStatus.IVERKSETTER_VEDTAK, StegType.JOURNALFØR_OG_DISTRIBUER_VEDTAKSBREV)

        val apiFeil =
            catchThrowableOfType<ApiFeil> { beslutteVedtakSteg.validerSteg(saksbehandling(behandling = behandling)) }

        assertThat(apiFeil.message).isEqualTo("Behandlingen er allerede besluttet. Status på behandling er 'Iverksetter vedtak'")
        assertHarOpprettetTaskerAvType()
    }

    @Test
    internal fun `skal hindre godkjenning av vedtak når det finnes åpen kjørelistebehandling`() {
        every { behandlingService.harÅpenKjørelisteBehandling(any()) } returns true
        every { totrinnskontrollService.lagreTotrinnskontrollOgReturnerSaksbehandler(any(), any()) } returns innloggetBeslutter
        every { oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(any(), any()) } returns null

        val dagligReiseFagsak =
            fagsak(
                stønadstype = Stønadstype.DAGLIG_REISE_TSO,
                id = fagsak.id,
                identer = fagsak.personIdenter,
            )
        val dagligReiseBehandling =
            saksbehandling(
                dagligReiseFagsak,
                behandling(
                    fagsak = dagligReiseFagsak,
                    id = behandlingId,
                    type = BehandlingType.REVURDERING,
                    status = BehandlingStatus.FATTER_VEDTAK,
                    steg = beslutteVedtakSteg.stegType(),
                    resultat = BehandlingResultat.IKKE_SATT,
                    årsak = BehandlingÅrsak.SØKNAD,
                ),
            )

        val feil =
            catchThrowableOfType<ApiFeil> {
                beslutteVedtakSteg.utførOgReturnerNesteSteg(
                    dagligReiseBehandling,
                    BeslutteVedtakDto(godkjent = true, begrunnelse = null, årsakerUnderkjent = emptyList()),
                )
            }

        assertThat(feil.feil)
            .contains("Det finnes en åpen kjørelistebehandling. Behandle denne før vedtaket besluttes.")
    }

    @Test
    internal fun `skal tillate underkjenning av vedtak selv om det finnes åpen kjørelistebehandling`() {
        every { behandlingService.harÅpenKjørelisteBehandling(any()) } returns true
        every { totrinnskontrollService.lagreTotrinnskontrollOgReturnerSaksbehandler(any(), any()) } returns innloggetBeslutter
        every { oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(any(), any()) } returns null

        val dagligReiseFagsak =
            fagsak(
                stønadstype = Stønadstype.DAGLIG_REISE_TSO,
                id = fagsak.id,
                identer = fagsak.personIdenter,
            )
        val dagligReiseBehandling =
            saksbehandling(
                dagligReiseFagsak,
                behandling(
                    fagsak = dagligReiseFagsak,
                    id = behandlingId,
                    type = BehandlingType.REVURDERING,
                    status = BehandlingStatus.FATTER_VEDTAK,
                    steg = beslutteVedtakSteg.stegType(),
                    resultat = BehandlingResultat.IKKE_SATT,
                    årsak = BehandlingÅrsak.SØKNAD,
                ),
            )

        val nesteSteg =
            beslutteVedtakSteg.utførOgReturnerNesteSteg(
                dagligReiseBehandling,
                BeslutteVedtakDto(godkjent = false, begrunnelse = "Feil i vedtaket", årsakerUnderkjent = emptyList()),
            )

        assertThat(nesteSteg).isEqualTo(StegType.SEND_TIL_BESLUTTER)
    }

    private fun assertHarOpprettetTaskerAvType(vararg typeTask: String) {
        assertThat(taskSlot.map { it.type }).containsExactlyInAnyOrder(*typeTask)
    }

    private fun utførTotrinnskontroll(
        godkjent: Boolean,
        saksbehandling: Saksbehandling = opprettSaksbehandling(),
        begrunnelse: String? = null,
        årsakerUnderkjent: List<ÅrsakUnderkjent> = emptyList(),
    ): StegType =
        beslutteVedtakSteg.utførOgReturnerNesteSteg(
            saksbehandling,
            BeslutteVedtakDto(godkjent = godkjent, begrunnelse = begrunnelse, årsakerUnderkjent = årsakerUnderkjent),
        )

    private fun opprettSaksbehandling(årsak: BehandlingÅrsak = BehandlingÅrsak.SØKNAD) =
        saksbehandling(
            fagsak,
            behandling(
                fagsak = fagsak,
                id = behandlingId,
                type = BehandlingType.FØRSTEGANGSBEHANDLING,
                status = BehandlingStatus.FATTER_VEDTAK,
                steg = beslutteVedtakSteg.stegType(),
                resultat = BehandlingResultat.IKKE_SATT,
                årsak = årsak,
                kategori = BehandlingKategori.NASJONAL,
            ),
        )
}
