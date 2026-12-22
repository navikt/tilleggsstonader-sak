package no.nav.tilleggsstonader.sak.brev.kjørelistebrev

import io.mockk.CapturingSlot
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Saksbehandler
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingMetode
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.brev.brevmottaker.BrevmottakerVedtaksbrevRepository
import no.nav.tilleggsstonader.sak.brev.brevmottaker.domain.BrevmottakerVedtaksbrev
import no.nav.tilleggsstonader.sak.brev.brevmottaker.domain.Mottaker
import no.nav.tilleggsstonader.sak.brev.brevmottaker.domain.MottakerRolle
import no.nav.tilleggsstonader.sak.brev.brevmottaker.domain.MottakerType
import no.nav.tilleggsstonader.sak.infrastruktur.database.Fil
import no.nav.tilleggsstonader.sak.interntVedtak.HtmlifyClient
import no.nav.tilleggsstonader.sak.journalføring.FamilieDokumentClient
import no.nav.tilleggsstonader.sak.journalføring.JournalpostService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.opplysninger.tilordnetSaksbehandler.TilordnetSaksbehandlerClient
import no.nav.tilleggsstonader.sak.util.BrukerContextUtil
import no.nav.tilleggsstonader.sak.util.JournalpostUtil
import no.nav.tilleggsstonader.sak.util.RammevedtakPrivatBilUtil.rammevedtakPrivatBil
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.vedtak.Beregningsomfang
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatDagligReise
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatForReisePrivatBil
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatForReisePrivatBilDag
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatForReisePrivatBilGrunnlag
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatForReisePrivatBilPeriode
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.domain.GeneriskVedtak
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseDagligReise
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.TotrinnskontrollService
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.domain.TotrinnInternStatus
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.domain.Totrinnskontroll
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class KjørelisteBehandlingBrevServiceTest {
    private val kjørelisteBehandlingBrevRepository = mockk<KjørelisteBehandlingBrevRepository>()
    private val familieDokumentClient = mockk<FamilieDokumentClient>()
    private val htmlifyClient = mockk<HtmlifyClient>()
    private val personService = mockk<PersonService>()
    private val vedtakService = mockk<VedtakService>()
    private val behandlingService = mockk<BehandlingService>()
    private val totrinnskontrollService = mockk<TotrinnskontrollService>()
    private val oppgaveService = mockk<OppgaveService>()
    private val tilordnetSaksbehandlerClient = mockk<TilordnetSaksbehandlerClient>()
    private val brevmottakerVedtaksbrevRepository = mockk<BrevmottakerVedtaksbrevRepository>()
    private val journalpostService = mockk<JournalpostService>()

    private val service =
        KjørelisteBehandlingBrevService(
            kjørelisteBehandlingBrevRepository = kjørelisteBehandlingBrevRepository,
            familieDokumentClient = familieDokumentClient,
            htmlifyClient = htmlifyClient,
            personService = personService,
            vedtakService = vedtakService,
            behandlingService = behandlingService,
            totrinnskontrollService = totrinnskontrollService,
            oppgaveService = oppgaveService,
            tilordnetSaksbehandlerClient = tilordnetSaksbehandlerClient,
            brevmottakerVedtaksbrevRepository = brevmottakerVedtaksbrevRepository,
            journalpostService = journalpostService,
        )

    private val reiseId = ReiseId.random()
    private val fomUke1 = 5 januar 2026
    private val tomUke1 = 11 januar 2026
    private val fomUke2 = 12 januar 2026
    private val tomUke2 = 18 januar 2026

    private val saksbehandling =
        saksbehandling(
            fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSR),
            status = BehandlingStatus.OPPRETTET,
            type = BehandlingType.KJØRELISTE,
            behandlingMetode = BehandlingMetode.AUTOMATISK,
        )

    @BeforeEach
    fun setUp() {
        BrukerContextUtil.mockBrukerContext()
        every { behandlingService.hentSaksbehandling(saksbehandling.id) } returns saksbehandling
        every { personService.hentVisningsnavnForPerson(any()) } returns "Test Person"
        every { familieDokumentClient.genererPdf(any()) } returns ByteArray(0)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns null
        every { kjørelisteBehandlingBrevRepository.insert(any()) } answers { firstArg() }
        every { kjørelisteBehandlingBrevRepository.update(any()) } answers { firstArg() }
        mockSaksbehandlerInfo(SAKSBEHANDLER, "Saks", "Behandler")
        mockSaksbehandlerInfo(BESLUTTER, "Besl", "Utter")
    }

    @AfterEach
    fun tearDown() {
        BrukerContextUtil.clearBrukerContext()
    }

    @Test
    fun `filtrer bort perioder fra tidligere vedtak i brev`() {
        val periodeFraTidligereVedtak = lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = true)
        val nyPeriode = lagPeriode(fomUke2, tomUke2, fraTidligereVedtak = false)

        val slot = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(slot)) } returns "<html/>"

        mockVedtak(listOf(periodeFraTidligereVedtak, nyPeriode))
        service.hentEllerGenererBrev(saksbehandling.id)

        val perioder =
            slot.captured.beregning.reiser
                .single()
                .perioder
        assertThat(perioder).hasSize(1)
        assertThat(perioder.single().fraTidligereVedtak).isFalse()
        assertThat(perioder.single().fom).isEqualTo(fomUke2)
    }

    @Test
    fun `ta med alle perioder når ingen er fra tidligere vedtak`() {
        val periode1 = lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)
        val periode2 = lagPeriode(fomUke2, tomUke2, fraTidligereVedtak = false)

        val slot = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(slot)) } returns "<html/>"

        mockVedtak(listOf(periode1, periode2))
        service.hentEllerGenererBrev(saksbehandling.id)

        val perioder =
            slot.captured.beregning.reiser
                .single()
                .perioder
        assertThat(perioder).hasSize(2)
        assertThat(perioder.none { it.fraTidligereVedtak }).isTrue()
    }

    @Test
    fun `reise med kun perioder fra tidligere vedtak filtreres bort fra brev`() {
        val periode1 = lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = true)
        val periode2 = lagPeriode(fomUke2, tomUke2, fraTidligereVedtak = true)

        val slot = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(slot)) } returns "<html/>"

        mockVedtak(listOf(periode1, periode2))
        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(slot.captured.beregning.reiser).isEmpty()
    }

    @Test
    fun `satser er tomme når alle perioder er fra tidligere vedtak`() {
        val periode1 = lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = true)
        val periode2 = lagPeriode(fomUke2, tomUke2, fraTidligereVedtak = true)

        val slot = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(slot)) } returns "<html/>"

        mockVedtak(listOf(periode1, periode2))
        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(slot.captured.satser).isEmpty()
    }

    @Test
    fun `opprettBrevHvisDetIkkeFinnes lagrer pdf og html`() {
        mockHtmlify()
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))
        every { familieDokumentClient.genererPdf("<html/>") } returns byteArrayOf(1, 2)

        service.opprettBrevHvisDetIkkeFinnes(saksbehandling.id)

        verify(exactly = 1) {
            kjørelisteBehandlingBrevRepository.insert(
                match {
                    it.behandlingId == saksbehandling.id &&
                        it.saksbehandlerHtml == "<html/>" &&
                        it.pdf == Fil(byteArrayOf(1, 2)) &&
                        it.saksbehandlerIdent == "VL"
                },
            )
        }
    }

    @Test
    fun `opprettBrevHvisDetIkkeFinnes endrer ikke eksisterende brev`() {
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns lagMetadata("begrunnelse")

        service.opprettBrevHvisDetIkkeFinnes(saksbehandling.id)

        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.insert(any()) }
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.update(any()) }
    }

    @Test
    fun `forhåndsvisning hos beslutter bruker lagret begrunnelse uten å overskrive brevet`() {
        mockFatterVedtak(oppgaveEier = BESLUTTER)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns lagMetadata("lagret")
        val request = mockHtmlify()
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(request.captured.begrunnelse).isEqualTo("lagret")
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.insert(any()) }
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.update(any()) }
    }

    @Test
    fun `hentEllerGenererBrev feiler når låst behandling mangler lagret brev`() {
        mockBehandling(status = BehandlingStatus.FATTER_VEDTAK)

        assertThatThrownBy { service.hentEllerGenererBrev(saksbehandling.id) }
            .hasMessageContaining("Finner ikke kjørelistebrev")
    }

    @Test
    fun `oppdaterBegrunnelse lagrer ny begrunnelse og tilhørende pdf`() {
        val eksisterende = lagMetadata("gammel")
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns eksisterende
        val lagret = slot<LagretKjørelisteBehandlingBrev>()
        every { kjørelisteBehandlingBrevRepository.update(capture(lagret)) } answers { firstArg() }
        val request = mockHtmlify()
        every { familieDokumentClient.genererPdf("<html/>") } returns byteArrayOf(1, 2)
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        val brev = service.oppdaterBegrunnelseOgGenererBrev(saksbehandling.id, "  ny  ")

        assertThat(request.captured.begrunnelse).isEqualTo("ny")
        assertThat(lagret.captured.begrunnelse).isEqualTo("ny")
        assertThat(lagret.captured.pdf).isEqualTo(Fil(byteArrayOf(1, 2)))
        assertThat(lagret.captured.opprettetTid).isEqualTo(eksisterende.opprettetTid)
        assertThat(brev.begrunnelse).isEqualTo("ny")
    }

    @Test
    fun `oppdaterBegrunnelse med tom tekst fjerner lagret begrunnelse`() {
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns lagMetadata("gammel")
        val lagret = slot<LagretKjørelisteBehandlingBrev>()
        every { kjørelisteBehandlingBrevRepository.update(capture(lagret)) } answers { firstArg() }
        val request = mockHtmlify()
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        service.oppdaterBegrunnelseOgGenererBrev(saksbehandling.id, "   ")

        assertThat(lagret.captured.begrunnelse).isNull()
        assertThat(request.captured.begrunnelse).isNull()
    }

    @Test
    fun `oppdaterBegrunnelse avvises når behandlingen er låst`() {
        mockBehandling(status = BehandlingStatus.FATTER_VEDTAK)

        assertThatThrownBy { service.oppdaterBegrunnelseOgGenererBrev(saksbehandling.id, "ny") }
            .hasMessageContaining("Kan ikke gjøre endringer")
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.update(any()) }
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.insert(any()) }
    }

    @Test
    fun `automatisk behandling får verken saksbehandler eller beslutter på brevet`() {
        val request = mockHtmlify()
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(request.captured.saksbehandlerSignatur).isNull()
        assertThat(request.captured.beslutterSignatur).isNull()
    }

    @Test
    fun `under saksbehandling signerer innlogget saksbehandler, også etter underkjenning`() {
        mockBehandling(status = BehandlingStatus.UTREDES)
        every { totrinnskontrollService.hentTotrinnskontroll(saksbehandling.id) } returns
            totrinnskontroll(TotrinnInternStatus.UNDERKJENT, saksbehandler = "Z999999", beslutter = BESLUTTER)
        val request = mockHtmlify()
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        BrukerContextUtil.mockBrukerContext(preferredUsername = SAKSBEHANDLER)
        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(request.captured.saksbehandlerSignatur).isEqualTo(SAKSBEHANDLER)
        assertThat(request.captured.beslutterSignatur).isNull()
    }

    @Test
    fun `hos beslutter vises saksbehandler og eier av godkjenningsoppgaven uansett hvem som leser`() {
        mockFatterVedtak(oppgaveEier = BESLUTTER)
        val request = mockHtmlify()

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Z333333")
        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(request.captured.saksbehandlerSignatur).isEqualTo("Saks Behandler")
        assertThat(request.captured.beslutterSignatur).isEqualTo("Besl Utter")
    }

    @Test
    fun `hos beslutter vises bare saksbehandler når godkjenningsoppgaven ikke er fordelt`() {
        mockFatterVedtak(oppgaveEier = null)
        val request = mockHtmlify()

        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(request.captured.saksbehandlerSignatur).isEqualTo("Saks Behandler")
        assertThat(request.captured.beslutterSignatur).isNull()
    }

    @Test
    fun `saksbehandler som eier godkjenningsoppgaven vises ikke som beslutter`() {
        mockFatterVedtak(oppgaveEier = SAKSBEHANDLER)
        val request = mockHtmlify()

        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(request.captured.beslutterSignatur).isNull()
    }

    @Test
    fun `brevet som genereres og lagres for journalføring bruker signaturer fra totrinnskontrollen`() {
        val godkjentBehandling = saksbehandling.copy(behandlingMetode = BehandlingMetode.MANUELL, status = BehandlingStatus.FERDIGSTILT)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns lagMetadata(null)
        every { totrinnskontrollService.hentTotrinnskontroll(saksbehandling.id) } returns
            totrinnskontroll(TotrinnInternStatus.GODKJENT, beslutter = BESLUTTER)
        val request = mockHtmlify()
        every { familieDokumentClient.genererPdf("<html/>") } returns byteArrayOf(1, 2)
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        BrukerContextUtil.clearBrukerContext()
        val brev = service.genererBrevForJournalføring(godkjentBehandling)

        assertThat(request.captured.saksbehandlerSignatur).isEqualTo("Saks Behandler")
        assertThat(request.captured.beslutterSignatur).isEqualTo("Besl Utter")
        verify {
            kjørelisteBehandlingBrevRepository.update(
                match { it.pdf == Fil(brev.pdf) && it.saksbehandlerIdent == SAKSBEHANDLER },
            )
        }
        verify(exactly = 0) { oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(any(), any()) }
    }

    @Test
    fun `godkjent manuell behandling uten beslutter feiler`() {
        mockBehandling(status = BehandlingStatus.FERDIGSTILT)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns lagMetadata(null)
        every { totrinnskontrollService.hentTotrinnskontroll(saksbehandling.id) } returns
            totrinnskontroll(TotrinnInternStatus.GODKJENT, beslutter = "VL")
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        assertThatThrownBy { service.hentEllerGenererBrev(saksbehandling.id) }
            .hasMessageContaining("Mangler saksbehandler eller beslutter")
    }

    @Test
    fun `ferdigstilt innvilget behandling viser første dokument på brukerens journalpost`() {
        mockFerdigstiltBehandling(BehandlingResultat.INNVILGET)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns lagMetadata("lagret")
        every { brevmottakerVedtaksbrevRepository.findByBehandlingId(saksbehandling.id) } returns
            listOf(brevmottaker(MottakerRolle.FULLMEKTIG, "123"), brevmottaker(MottakerRolle.BRUKER, "456"))
        val dokument = JournalpostUtil.lagDokument(filnavn = "vedtaksbrev.pdf")
        val vedlegg = JournalpostUtil.lagDokument(filnavn = "vedlegg.pdf")
        val journalpost = JournalpostUtil.lagJournalpost(id = "456", dokumenter = listOf(dokument, vedlegg))
        every { journalpostService.hentJournalpost("456") } returns journalpost
        every { journalpostService.hentDokument(journalpost, dokument.dokumentInfoId) } returns byteArrayOf(1, 2)

        val brev = service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(brev.pdf).containsExactly(1, 2)
        assertThat(brev.begrunnelse).isEqualTo("lagret")
        verify(exactly = 0) { familieDokumentClient.genererPdf(any()) }
    }

    @Test
    fun `ferdigstilt innvilget behandling bruker ikke fullmektigens journalpost mens brukers brev venter på journalføring`() {
        mockFerdigstiltBehandling(BehandlingResultat.INNVILGET)
        every { brevmottakerVedtaksbrevRepository.findByBehandlingId(saksbehandling.id) } returns
            listOf(brevmottaker(MottakerRolle.FULLMEKTIG, "123"), brevmottaker(MottakerRolle.BRUKER, null))

        assertThatThrownBy { service.hentEllerGenererBrev(saksbehandling.id) }
            .hasMessageContaining("Finner ikke journalført kjørelistebrev")
        verify(exactly = 0) { journalpostService.hentJournalpost(any()) }
        verify(exactly = 0) { familieDokumentClient.genererPdf(any()) }
    }

    @Test
    fun `ferdigstilt henlagt behandling slår ikke opp journalført brev`() {
        mockFerdigstiltBehandling(BehandlingResultat.HENLAGT)

        assertThatThrownBy { service.hentEllerGenererBrev(saksbehandling.id) }
            .hasMessageContaining("Finner ikke kjørelistebrev")
        verify(exactly = 0) { brevmottakerVedtaksbrevRepository.findByBehandlingId(any()) }
    }

    @Test
    fun `hentEllerGenererBrev avviser ferdigstilt innvilget behandling som ikke gjelder kjøreliste`() {
        every { behandlingService.hentSaksbehandling(saksbehandling.id) } returns
            saksbehandling.copy(
                type = BehandlingType.FØRSTEGANGSBEHANDLING,
                status = BehandlingStatus.FERDIGSTILT,
                resultat = BehandlingResultat.INNVILGET,
            )

        assertThatThrownBy { service.hentEllerGenererBrev(saksbehandling.id) }
            .hasMessageContaining("er ikke en kjørelistebehandling")
        verify(exactly = 0) { brevmottakerVedtaksbrevRepository.findByBehandlingId(any()) }
    }

    private fun mockFerdigstiltBehandling(resultat: BehandlingResultat) {
        every { behandlingService.hentSaksbehandling(saksbehandling.id) } returns
            saksbehandling.copy(status = BehandlingStatus.FERDIGSTILT, resultat = resultat)
    }

    private fun brevmottaker(
        rolle: MottakerRolle,
        journalpostId: String?,
    ) = BrevmottakerVedtaksbrev(
        behandlingId = saksbehandling.id,
        mottaker = Mottaker(mottakerRolle = rolle, mottakerType = MottakerType.PERSON, ident = saksbehandling.ident),
        journalpostId = journalpostId,
    )

    private fun mockHtmlify(): CapturingSlot<KjørelisteBehandlingBrevRequest> {
        val request = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(request)) } returns "<html/>"
        return request
    }

    private fun mockBehandling(status: BehandlingStatus) {
        every { behandlingService.hentSaksbehandling(saksbehandling.id) } returns
            saksbehandling.copy(behandlingMetode = BehandlingMetode.MANUELL, status = status)
    }

    private fun mockFatterVedtak(oppgaveEier: String?) {
        mockBehandling(status = BehandlingStatus.FATTER_VEDTAK)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns lagMetadata(null)
        every { totrinnskontrollService.hentTotrinnskontroll(saksbehandling.id) } returns
            totrinnskontroll(TotrinnInternStatus.KAN_FATTE_VEDTAK)
        every {
            oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(saksbehandling.id, Oppgavetype.GodkjenneVedtak)
        } returns mockk { every { tilordnetSaksbehandler } returns oppgaveEier }
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))
    }

    private fun totrinnskontroll(
        status: TotrinnInternStatus,
        saksbehandler: String = SAKSBEHANDLER,
        beslutter: String? = null,
    ) = Totrinnskontroll(
        behandlingId = saksbehandling.id,
        saksbehandler = saksbehandler,
        status = status,
        beslutter = beslutter,
    )

    private fun mockSaksbehandlerInfo(
        navIdent: String,
        fornavn: String,
        etternavn: String,
    ) {
        every { tilordnetSaksbehandlerClient.hentSaksbehandlerInfo(navIdent) } returns
            mockk<Saksbehandler> {
                every { this@mockk.fornavn } returns fornavn
                every { this@mockk.etternavn } returns etternavn
            }
    }

    private fun lagMetadata(begrunnelse: String?) =
        LagretKjørelisteBehandlingBrev(
            behandlingId = saksbehandling.id,
            saksbehandlerHtml = "<html/>",
            pdf = Fil(byteArrayOf(3, 4)),
            saksbehandlerIdent = SAKSBEHANDLER,
            begrunnelse = begrunnelse,
            opprettetTid = LocalDateTime.of(2026, 1, 1, 12, 0),
        )

    private fun lagPeriode(
        fom: LocalDate,
        tom: LocalDate,
        fraTidligereVedtak: Boolean,
    ) = BeregningsresultatForReisePrivatBilPeriode(
        fom = fom,
        tom = tom,
        grunnlag =
            BeregningsresultatForReisePrivatBilGrunnlag(
                dager =
                    listOf(
                        BeregningsresultatForReisePrivatBilDag(
                            dato = fom,
                            parkeringskostnad = 0,
                            dagsatsUtenParkering = 100.toBigDecimal(),
                            stønadsbeløpForDag = 100.toBigDecimal(),
                        ),
                    ),
            ),
        stønadsbeløp = 100.toBigDecimal(),
        brukersNavKontor = null,
        fraTidligereVedtak = fraTidligereVedtak,
    )

    private fun mockVedtak(perioder: List<BeregningsresultatForReisePrivatBilPeriode>) {
        val beregningsresultat =
            BeregningsresultatPrivatBil(
                reiser =
                    listOf(
                        BeregningsresultatForReisePrivatBil(
                            reiseId = reiseId,
                            perioder = perioder,
                        ),
                    ),
            )
        val rammevedtak =
            rammevedtakPrivatBil(
                reiseId = reiseId,
                fom = fomUke1,
                tom = tomUke2,
            )
        val vedtak =
            GeneriskVedtak(
                behandlingId = saksbehandling.id,
                data =
                    InnvilgelseDagligReise(
                        beregningsresultat =
                            BeregningsresultatDagligReise(
                                offentligTransport = null,
                                privatBil = beregningsresultat,
                            ),
                        rammevedtakPrivatBil = rammevedtak,
                        vedtaksperioder = emptyList(),
                        beregningsplan = Beregningsplan(omfang = Beregningsomfang.ALLE_PERIODER),
                    ),
                gitVersjon = null,
                tidligsteEndring = null,
            )
        every { vedtakService.hentVedtakEllerFeil(saksbehandling.id) } returns vedtak
    }

    companion object {
        private const val SAKSBEHANDLER = "Z111111"
        private const val BESLUTTER = "Z222222"
    }
}
