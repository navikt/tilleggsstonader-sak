package no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll

import io.micrometer.core.instrument.Metrics
import no.nav.familie.prosessering.internal.TaskService
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.felles.gjelderDagligReise
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingMetode
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.BehandlingSteg
import no.nav.tilleggsstonader.sak.behandlingsflyt.FerdigstillBehandlingTask
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.brev.kjørelistebrev.KjørelisteBehandlingBrevService
import no.nav.tilleggsstonader.sak.brev.vedtaksbrev.BrevService
import no.nav.tilleggsstonader.sak.brev.vedtaksbrev.JournalførVedtaksbrevTask
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OpprettOppgave
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.tasks.FerdigstillOppgaveTask
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.tasks.OpprettOppgaveTask
import no.nav.tilleggsstonader.sak.privatbil.FullførKjørelistebehandlingService
import no.nav.tilleggsstonader.sak.utbetaling.iverksetting.IverksettService
import no.nav.tilleggsstonader.sak.vedtak.TypeVedtak
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.tilBehandlingResult
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.dto.BeslutteVedtakDto
import org.springframework.stereotype.Service

/**
 * Det er litt blandning av begrep, totrinnskontroll, beslutte steg, etc
 * Burde det hete totrinnskontroll?
 * Endepunkt?
 * Steget?
 *
 * BeslutteVedtakController
 *
 */

@Service
class BeslutteVedtakSteg(
    private val fagsakService: FagsakService,
    private val behandlingService: BehandlingService,
    private val oppgaveService: OppgaveService,
    private val taskService: TaskService,
    private val totrinnskontrollService: TotrinnskontrollService,
    private val vedtakService: VedtakService,
    private val brevService: BrevService,
    private val iverksettService: IverksettService,
    private val fullførKjørelistebehandlingService: FullførKjørelistebehandlingService,
    private val kjørelisteBehandlingBrevService: KjørelisteBehandlingBrevService,
) : BehandlingSteg<BeslutteVedtakDto> {
    override fun validerSteg(saksbehandling: Saksbehandling) {
        brukerfeilHvis(saksbehandling.steg.kommerEtter(stegType())) {
            "Behandlingen er allerede besluttet. Status på behandling er '${saksbehandling.status.visningsnavn()}'"
        }
        feilHvis(saksbehandling.steg != stegType()) {
            "Behandling er i feil steg=${saksbehandling.steg}"
        }
    }

    override fun utførOgReturnerNesteSteg(
        saksbehandling: Saksbehandling,
        data: BeslutteVedtakDto,
    ): StegType {
        fagsakService.fagsakMedOppdatertPersonIdent(saksbehandling.fagsakId)
        val saksbehandler = totrinnskontrollService.lagreTotrinnskontrollOgReturnerSaksbehandler(saksbehandling, data)

        ferdigstillOppgave(saksbehandling)

        return if (data.godkjent) {
            validerIngenKjørelistePåVent(saksbehandling)
            if (erManuellKjørelistebehandling(saksbehandling)) {
                kjørelisteBehandlingBrevService.lagEndeligBeslutterbrev(saksbehandling)
                fullførKjørelistebehandlingService.fullførKjørelistebehandling(saksbehandling)
                StegType.FERDIGSTILLE_BEHANDLING
            } else {
                val typeVedtak = vedtakService.hentVedtaksresultat(saksbehandling)
                vedtakCounter(saksbehandling.stønadstype, typeVedtak).increment()
                oppdaterResultatPåBehandling(saksbehandling, typeVedtak)

                iverksettService.iverksettBehandlingFørsteGang(saksbehandling.id)
                if (saksbehandling.skalIkkeSendeBrev) {
                    taskService.save(FerdigstillBehandlingTask.opprettTask(saksbehandling))
                    StegType.FERDIGSTILLE_BEHANDLING
                } else {
                    brevService.lagEndeligBeslutterbrev(saksbehandling)
                    opprettJournalførVedtaksbrevTask(saksbehandling)
                    StegType.JOURNALFØR_OG_DISTRIBUER_VEDTAKSBREV
                }
            }
        } else {
            opprettBehandleUnderkjentVedtakOppgave(saksbehandling, saksbehandler)
            StegType.SEND_TIL_BESLUTTER
        }
    }

    private fun opprettJournalførVedtaksbrevTask(saksbehandling: Saksbehandling) {
        taskService.save(JournalførVedtaksbrevTask.opprettTask(saksbehandling.id))
    }

    private fun oppdaterResultatPåBehandling(
        saksbehandling: Saksbehandling,
        typeVedtak: TypeVedtak,
    ) {
        behandlingService.oppdaterResultatPåBehandling(
            behandlingId = saksbehandling.id,
            behandlingResultat = typeVedtak.tilBehandlingResult(),
        )
    }

    private fun opprettBehandleUnderkjentVedtakOppgave(
        saksbehandling: Saksbehandling,
        navIdent: String,
    ) {
        taskService.save(
            OpprettOppgaveTask.opprettTask(
                behandlingId = saksbehandling.id,
                OpprettOppgave(
                    oppgavetype = Oppgavetype.BehandleUnderkjentVedtak,
                    tilordnetNavIdent = navIdent,
                ),
            ),
        )
    }

    private fun ferdigstillOppgave(saksbehandling: Saksbehandling): Long? {
        val oppgavetype = Oppgavetype.GodkjenneVedtak
        return oppgaveService.hentOppgaveDomainSomIkkeErFerdigstilt(saksbehandling.id, oppgavetype)?.let {
            taskService.save(
                FerdigstillOppgaveTask.opprettTask(
                    behandlingId = saksbehandling.id,
                    oppgavetype = oppgavetype,
                    oppgaveId = it.gsakOppgaveId,
                ),
            )
            it.gsakOppgaveId
        }
    }

    override fun utførSteg(
        saksbehandling: Saksbehandling,
        data: BeslutteVedtakDto,
    ) {
        error("Bruker utførOgReturnerNesteSteg i stedet for utførSteg")
    }

    override fun stegType(): StegType = StegType.BESLUTTE_VEDTAK

    override fun settInnHistorikk(): Boolean = false

    private fun erManuellKjørelistebehandling(saksbehandling: Saksbehandling): Boolean =
        saksbehandling.erKjørelisteBehandling() &&
            saksbehandling.behandlingMetode == BehandlingMetode.MANUELL

    private fun validerIngenKjørelistePåVent(saksbehandling: Saksbehandling) {
        if (!saksbehandling.stønadstype.gjelderDagligReise() || saksbehandling.erKjørelisteBehandling()) {
            return
        }

        brukerfeilHvis(behandlingService.harÅpenKjørelisteBehandling(saksbehandling.fagsakId)) {
            "Det finnes en åpen kjørelistebehandling. Behandle denne før vedtaket besluttes."
        }
    }

    companion object {
        init {
            // Initialiserer slik at de starter på 0
            Stønadstype.entries.forEach { stønadstype ->
                TypeVedtak.entries.forEach { typeVedtak ->
                    vedtakCounter(stønadstype, typeVedtak)
                }
            }
        }

        fun vedtakCounter(
            stønadstype: Stønadstype,
            typeVedtak: TypeVedtak,
        ) = Metrics.counter("vedtak.fattet", "stonad", stønadstype.name, "typevedtak", typeVedtak.name)
    }
}
