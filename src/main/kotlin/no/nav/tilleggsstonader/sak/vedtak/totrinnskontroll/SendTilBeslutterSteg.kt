package no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll

import no.nav.familie.prosessering.internal.TaskService
import no.nav.tilleggsstonader.kontrakter.felles.gjelderDagligReise
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.BehandlingSteg
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.brev.brevmottaker.BrevmottakereService
import no.nav.tilleggsstonader.sak.brev.kjørelistebrev.KjørelisteBehandlingBrevRepository
import no.nav.tilleggsstonader.sak.brev.kjørelistebrev.KjørelisteBehandlingBrevService
import no.nav.tilleggsstonader.sak.brev.vedtaksbrev.VedtaksbrevRepository
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.SikkerhetContext
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveDomain
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OpprettOppgave
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.tasks.FerdigstillOppgaveTask
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.tasks.OpprettOppgaveTask
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.domain.TotrinnInternStatus
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.dto.SendTilBeslutterRequest
import org.springframework.stereotype.Service

@Service
class SendTilBeslutterSteg(
    private val taskService: TaskService,
    private val behandlingService: BehandlingService,
    private val vedtaksbrevRepository: VedtaksbrevRepository,
    private val kjørelisteBehandlingBrevRepository: KjørelisteBehandlingBrevRepository,
    private val kjørelisteBehandlingBrevService: KjørelisteBehandlingBrevService,
    private val oppgaveService: OppgaveService,
    private val totrinnskontrollService: TotrinnskontrollService,
    private val brevmottakereService: BrevmottakereService,
) : BehandlingSteg<SendTilBeslutterRequest> {
    override fun validerSteg(saksbehandling: Saksbehandling) {
        brukerfeilHvis(saksbehandling.steg != stegType()) {
            "Behandling er i feil steg=${saksbehandling.steg}"
        }
        /* TODO feilutbetaling tilbakekreving
        brukerfeilHvis(saksbehandlerMåTaStilingTilTilbakekreving(saksbehandling)) {
            "Feilutbetaling detektert. Må ta stilling til feilutbetalingsvarsel under simulering"
        }
         */
        validerSaksbehandlersignatur(saksbehandling)
        validerOppgaver(saksbehandling)
        validerIngenKjørelistePåVent(saksbehandling)
    }

    override fun utførSteg(
        saksbehandling: Saksbehandling,
        data: SendTilBeslutterRequest,
    ) {
        if (saksbehandling.erKjørelisteBehandling()) {
            brevmottakereService.hentEllerOpprettBrevmottakere(saksbehandling.id)
            kjørelisteBehandlingBrevService.lagSaksbehandlerbrev(saksbehandling)
        } else {
            validerBrevmottakere(saksbehandling)
        }
        behandlingService.oppdaterStatusPåBehandling(saksbehandling.id, BehandlingStatus.FATTER_VEDTAK)
        ferdigstillOppgave(saksbehandling)
        totrinnskontrollService.sendtilBeslutter(saksbehandling, data)
        opprettGodkjennVedtakOppgave(saksbehandling)
    }

    private fun opprettGodkjennVedtakOppgave(saksbehandling: Saksbehandling) {
        taskService.save(
            OpprettOppgaveTask.opprettTask(
                behandlingId = saksbehandling.id,
                oppgave =
                    OpprettOppgave(
                        oppgavetype = Oppgavetype.GodkjenneVedtak,
                        beskrivelse = "Sendt til godkjenning av ${SikkerhetContext.hentSaksbehandlerNavn(true)}.",
                    ),
            ),
        )
    }

    private fun validerBrevmottakere(saksbehandling: Saksbehandling) {
        if (saksbehandling.skalIkkeSendeBrev) {
            return
        }

        brukerfeilHvis(
            !brevmottakereService.harBrevmottakere(saksbehandling.id),
        ) {
            "Det finnes ingen brevmottakere på behandlingen"
        }
    }

    private fun ferdigstillOppgave(saksbehandling: Saksbehandling) {
        val totrinnskontroll = totrinnskontrollService.hentTotrinnskontroll(saksbehandling.id)
        val oppgavetype =
            when {
                totrinnskontroll?.status == TotrinnInternStatus.UNDERKJENT -> Oppgavetype.BehandleUnderkjentVedtak
                saksbehandling.erKjørelisteBehandling() -> Oppgavetype.BehandleKjøreliste
                else -> Oppgavetype.BehandleSak
            }

        taskService.save(
            FerdigstillOppgaveTask.opprettTask(
                behandlingId = saksbehandling.id,
                oppgavetype,
                null,
            ),
        )
    }

    private fun validerSaksbehandlersignatur(saksbehandling: Saksbehandling) {
        if (saksbehandling.skalIkkeSendeBrev) return

        if (saksbehandling.erKjørelisteBehandling()) {
            val brev = kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id)
            brukerfeilHvis(brev == null) {
                "Brev må lagres før behandling kan sendes til beslutter"
            }
            // Saksbehandler settes på brevet når behandlingen sendes til beslutter
            return
        }

        val vedtaksbrev = vedtaksbrevRepository.findByIdOrThrow(saksbehandling.id)

        // TODO Okei? Vi ønsker jo heller å oppdatere signaturen i så tilfelle, det er den siste personen som sender inn som burde ha signaturen sin, vel?
        brukerfeilHvis(vedtaksbrev.saksbehandlerIdent != SikkerhetContext.hentSaksbehandler()) {
            "En annen saksbehandler har signert vedtaksbrevet"
        }
    }

    private fun validerOppgaver(saksbehandling: Saksbehandling) {
        val behandleSakOppgave = oppgaveService.finnBehandleSakOppgaveDomainSomIkkeErFerdigstilt(saksbehandling.id)
        brukerfeilHvis(behandleSakOppgave == null) {
            "Oppgaven for behandlingen er ikke tilgjengelig. Prøv igjen om litt."
        }
        validerAtOppgaveIkkeErPlukketAvAnnenSaksbehandler(behandleSakOppgave)

        brukerfeilHvis(
            oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(
                saksbehandling.id,
                Oppgavetype.GodkjenneVedtak,
            ) != null,
        ) {
            "Det finnes en Godkjenne Vedtak oppgave systemet må ferdigstille før behandlingen kan sendes til beslutter. Prøv igjen om litt"
        }
    }

    private fun validerAtOppgaveIkkeErPlukketAvAnnenSaksbehandler(behandleSakOppgave: OppgaveDomain) {
        val tilordnetRessurs = oppgaveService.hentOppgave(behandleSakOppgave.gsakOppgaveId).tilordnetRessurs
        brukerfeilHvis(tilordnetRessurs != null && tilordnetRessurs != SikkerhetContext.hentSaksbehandler()) {
            "Kan ikke sende til beslutter. Oppgaven for behandlingen er plukket av $tilordnetRessurs"
        }
    }

    override fun stegType(): StegType = StegType.SEND_TIL_BESLUTTER

    override fun settInnHistorikk(): Boolean = false

    private fun validerIngenKjørelistePåVent(saksbehandling: Saksbehandling) {
        if (!saksbehandling.stønadstype.gjelderDagligReise() || saksbehandling.erKjørelisteBehandling()) {
            return
        }

        brukerfeilHvis(behandlingService.harÅpenKjørelisteBehandling(saksbehandling.fagsakId)) {
            "Det finnes en åpen kjørelistebehandling. Behandle denne før du sender til beslutter."
        }
    }
}
