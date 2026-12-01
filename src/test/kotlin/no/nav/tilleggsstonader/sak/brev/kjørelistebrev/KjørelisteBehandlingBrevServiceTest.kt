package no.nav.tilleggsstonader.sak.brev.kjørelistebrev

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingMetode
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Fil
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.BehandlerRolle
import no.nav.tilleggsstonader.sak.interntVedtak.HtmlifyClient
import no.nav.tilleggsstonader.sak.journalføring.FamilieDokumentClient
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.tilgang.TilgangService
import no.nav.tilleggsstonader.sak.util.BrukerContextUtil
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
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

class KjørelisteBehandlingBrevServiceTest {
    private val kjørelisteBehandlingBrevRepository = mockk<KjørelisteBehandlingBrevRepository>()
    private val familieDokumentClient = mockk<FamilieDokumentClient>()
    private val htmlifyClient = mockk<HtmlifyClient>()
    private val personService = mockk<PersonService>()
    private val vedtakService = mockk<VedtakService>()
    private val behandlingService = mockk<BehandlingService>()
    private val tilgangService = mockk<TilgangService>()
    private val oppgaveService = mockk<OppgaveService>()

    private val service =
        KjørelisteBehandlingBrevService(
            kjørelisteBehandlingBrevRepository = kjørelisteBehandlingBrevRepository,
            familieDokumentClient = familieDokumentClient,
            htmlifyClient = htmlifyClient,
            personService = personService,
            vedtakService = vedtakService,
            behandlingService = behandlingService,
            tilgangService = tilgangService,
            oppgaveService = oppgaveService,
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
    fun `hentEllerGenererBrev regenererer brev når behandling er redigerbar og brev allerede finnes`() {
        val eksisterendeBrev = lagEksisterendeBrev()
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns eksisterendeBrev
        every { kjørelisteBehandlingBrevRepository.update(any()) } answers { firstArg() }
        every { htmlifyClient.genererKjørelisteBehandlingBrev(any()) } returns "<html>nytt brev</html>"

        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))
        service.hentEllerGenererBrev(saksbehandling.id)

        verify(exactly = 1) { htmlifyClient.genererKjørelisteBehandlingBrev(any()) }
        verify(exactly = 1) { kjørelisteBehandlingBrevRepository.update(any()) }
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.insert(any()) }
    }

    @Test
    fun `hentEllerGenererBrev bevarer eksisterende begrunnelse ved regenerering`() {
        val begrunnelse = "Eksisterende begrunnelse"
        val eksisterendeBrev = lagEksisterendeBrev(begrunnelse = begrunnelse)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns eksisterendeBrev
        every { kjørelisteBehandlingBrevRepository.update(any()) } answers { firstArg() }

        val slot = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(slot)) } returns "<html/>"

        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))
        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(slot.captured.begrunnelse).isEqualTo(begrunnelse)
    }

    @Test
    fun `hentEllerGenererBrev returnerer lagret brev uten å generere nytt når behandling er låst`() {
        val eksisterendeBrev = lagEksisterendeBrev()
        val låstSaksbehandling =
            saksbehandling(
                fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSR),
                status = BehandlingStatus.FATTER_VEDTAK,
                behandlingMetode = BehandlingMetode.AUTOMATISK,
            )
        every { behandlingService.hentSaksbehandling(any() as BehandlingId) } returns låstSaksbehandling
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(any()) } returns eksisterendeBrev

        val resultat = service.hentEllerGenererBrev(låstSaksbehandling.id)

        verify(exactly = 0) { htmlifyClient.genererKjørelisteBehandlingBrev(any()) }
        assertThat(resultat).isEqualTo(eksisterendeBrev)
    }

    @Test
    fun `lagSaksbehandlerbrevVedSendTilBeslutter setter innlogget saksbehandler på brevet`() {
        val manuellBehandling = saksbehandling.copy(behandlingMetode = BehandlingMetode.MANUELL)
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id) } returns
            lagEksisterendeBrev(begrunnelse = "begrunnelse", saksbehandlerIdent = "Bruker1")
        val lagretBrev = slot<KjørelisteBehandlingBrev>()
        every { kjørelisteBehandlingBrevRepository.update(capture(lagretBrev)) } answers { firstArg() }
        val request = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(request)) } returns "<html/>"
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Bruker2")
        service.lagSaksbehandlerbrev(manuellBehandling)

        assertThat(request.captured.saksbehandlerSignatur).isEqualTo("Bruker2")
        assertThat(request.captured.begrunnelse).isEqualTo("begrunnelse")
        assertThat(lagretBrev.captured.saksbehandlerIdent).isEqualTo("Bruker2")
    }

    @Test
    fun `automatisk behandling får verken saksbehandler eller beslutter på brevet`() {
        val request = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(request)) } returns "<html/>"
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))

        service.hentEllerGenererBrev(saksbehandling.id)

        assertThat(request.captured.saksbehandlerSignatur).isNull()
        assertThat(request.captured.beslutterSignatur).isNull()
    }

    @Test
    fun `beslutter som eier oppgaven settes på brevet ved visning`() {
        val beslutteBehandling = mockBeslutteBehandling(lagSendtBrev())
        mockOppgaveTilordnet("Beslutter")
        val request = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(request)) } returns "<html/>"
        val lagretBrev = slot<KjørelisteBehandlingBrev>()
        every { kjørelisteBehandlingBrevRepository.update(capture(lagretBrev)) } answers { firstArg() }

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Beslutter")
        service.hentEllerGenererBrev(beslutteBehandling.id)

        assertThat(request.captured.saksbehandlerSignatur).isEqualTo("Saksbehandler Navn")
        assertThat(request.captured.beslutterSignatur).isEqualTo("Beslutter")
        assertThat(request.captured.begrunnelse).isEqualTo("begrunnelse")
        assertThat(lagretBrev.captured.saksbehandlerIdent).isEqualTo("Saksbehandler")
        assertThat(lagretBrev.captured.beslutterIdent).isEqualTo("Beslutter")
        assertThat(lagretBrev.captured.besluttersignatur).isEqualTo("Beslutter")
    }

    @Test
    fun `brevet lages ikke på nytt når innlogget beslutter allerede står på brevet`() {
        val brev = lagSendtBrev().copy(beslutterIdent = "Beslutter", besluttersignatur = "Beslutter")
        val beslutteBehandling = mockBeslutteBehandling(brev)
        mockOppgaveTilordnet("Beslutter")

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Beslutter")
        val resultat = service.hentEllerGenererBrev(beslutteBehandling.id)

        assertThat(resultat).isEqualTo(brev)
        verify(exactly = 0) { htmlifyClient.genererKjørelisteBehandlingBrev(any()) }
    }

    @Test
    fun `beslutter som ikke eier oppgaven settes ikke på brevet`() {
        val brev = lagSendtBrev()
        val beslutteBehandling = mockBeslutteBehandling(brev)
        mockOppgaveTilordnet("AnnenBeslutter")

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Beslutter")
        val resultat = service.hentEllerGenererBrev(beslutteBehandling.id)

        assertThat(resultat).isEqualTo(brev)
        verify(exactly = 0) { htmlifyClient.genererKjørelisteBehandlingBrev(any()) }
    }

    @Test
    fun `saksbehandler som sendte til beslutter settes ikke som beslutter`() {
        val brev = lagSendtBrev()
        val beslutteBehandling = mockBeslutteBehandling(brev)
        mockOppgaveTilordnet("Saksbehandler")

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Saksbehandler")
        val resultat = service.hentEllerGenererBrev(beslutteBehandling.id)

        assertThat(resultat).isEqualTo(brev)
        verify(exactly = 0) { htmlifyClient.genererKjørelisteBehandlingBrev(any()) }
    }

    @Test
    fun `gammelt brev uten saksbehandlersignatur får ikke beslutter`() {
        val brev = lagEksisterendeBrev()
        val beslutteBehandling = mockBeslutteBehandling(brev)
        mockOppgaveTilordnet("Beslutter")

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Beslutter")
        service.hentEllerGenererBrev(beslutteBehandling.id)
        service.lagEndeligBeslutterbrev(beslutteBehandling)

        verify(exactly = 0) { htmlifyClient.genererKjørelisteBehandlingBrev(any()) }
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.update(any()) }
    }

    @Test
    fun `lagEndeligBeslutterbrev lager brevet på nytt når en annen beslutter står på brevet`() {
        val brev = lagSendtBrev().copy(beslutterIdent = "AnnenBeslutter", besluttersignatur = "AnnenBeslutter")
        val beslutteBehandling = mockBeslutteBehandling(brev)
        val request = slot<KjørelisteBehandlingBrevRequest>()
        every { htmlifyClient.genererKjørelisteBehandlingBrev(capture(request)) } returns "<html/>"
        val lagretBrev = slot<KjørelisteBehandlingBrev>()
        every { kjørelisteBehandlingBrevRepository.update(capture(lagretBrev)) } answers { firstArg() }

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Beslutter")
        service.lagEndeligBeslutterbrev(beslutteBehandling)

        assertThat(request.captured.beslutterSignatur).isEqualTo("Beslutter")
        assertThat(lagretBrev.captured.beslutterIdent).isEqualTo("Beslutter")
    }

    @Test
    fun `lagEndeligBeslutterbrev beholder brevet når innlogget beslutter allerede står på det`() {
        val brev = lagSendtBrev().copy(beslutterIdent = "Beslutter", besluttersignatur = "Beslutter")
        val beslutteBehandling = mockBeslutteBehandling(brev)

        BrukerContextUtil.mockBrukerContext(preferredUsername = "Beslutter")
        service.lagEndeligBeslutterbrev(beslutteBehandling)

        verify(exactly = 0) { htmlifyClient.genererKjørelisteBehandlingBrev(any()) }
        verify(exactly = 0) { kjørelisteBehandlingBrevRepository.update(any()) }
    }

    private fun lagSendtBrev() =
        lagEksisterendeBrev(begrunnelse = "begrunnelse", saksbehandlerIdent = "Saksbehandler")
            .copy(saksbehandlersignatur = "Saksbehandler Navn")

    private fun mockBeslutteBehandling(brev: KjørelisteBehandlingBrev): no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling {
        val beslutteBehandling = beslutteBehandling()
        every { behandlingService.hentSaksbehandling(beslutteBehandling.id) } returns beslutteBehandling
        every { kjørelisteBehandlingBrevRepository.findByBehandlingId(beslutteBehandling.id) } returns brev
        every { kjørelisteBehandlingBrevRepository.update(any()) } answers { firstArg() }
        every { tilgangService.harTilgangTilRolle(BehandlerRolle.BESLUTTER) } returns true
        every { htmlifyClient.genererKjørelisteBehandlingBrev(any()) } returns "<html/>"
        mockVedtak(listOf(lagPeriode(fomUke1, tomUke1, fraTidligereVedtak = false)))
        return beslutteBehandling
    }

    private fun mockOppgaveTilordnet(navIdent: String) {
        every {
            oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(saksbehandling.id, Oppgavetype.GodkjenneVedtak)
        } returns mockk { every { tilordnetSaksbehandler } returns navIdent }
    }

    private fun beslutteBehandling() =
        saksbehandling.copy(
            behandlingMetode = BehandlingMetode.MANUELL,
            steg = StegType.BESLUTTE_VEDTAK,
            status = BehandlingStatus.FATTER_VEDTAK,
        )

    private fun lagEksisterendeBrev(
        begrunnelse: String? = null,
        saksbehandlerIdent: String = "Z000001",
    ) = KjørelisteBehandlingBrev(
        behandlingId = saksbehandling.id,
        saksbehandlerHtml = "<html>gammelt brev</html>",
        pdf = Fil(ByteArray(0)),
        saksbehandlerIdent = saksbehandlerIdent,
        begrunnelse = begrunnelse,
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
}
