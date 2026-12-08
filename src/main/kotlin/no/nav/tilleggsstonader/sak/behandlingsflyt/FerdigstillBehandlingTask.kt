package no.nav.tilleggsstonader.sak.behandlingsflyt

import no.nav.familie.prosessering.AsyncTaskStep
import no.nav.familie.prosessering.TaskStepBeskrivelse
import no.nav.familie.prosessering.domene.Task
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandling.vent.TaAvVentService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import org.springframework.stereotype.Service
import java.util.Properties

@Service
@TaskStepBeskrivelse(
    taskStepType = FerdigstillBehandlingTask.TYPE,
    maxAntallFeil = 50,
    settTilManuellOppfølgning = true,
    triggerTidVedFeilISekunder = 15 * 60L,
    beskrivelse = "Ferdigstill behandling.",
)
class FerdigstillBehandlingTask(
    private val stegService: StegService,
    private val ferdigstillBehandlingSteg: FerdigstillBehandlingSteg,
    private val taAvVentService: TaAvVentService,
) : AsyncTaskStep {
    override fun doTask(task: Task) {
        val behandlingId = BehandlingId.fromString(task.payload)
        val ferdigstiltBehandling = stegService.håndterSteg(behandlingId, ferdigstillBehandlingSteg)
        taAvVentService.taAvVentEldsteBehandlingSomVenterPåAnnenBehandling(ferdigstiltBehandling.fagsakId)
    }

    companion object {
        fun opprettTask(saksbehandling: Saksbehandling): Task =
            Task(
                type = TYPE,
                payload = saksbehandling.id.toString(),
                properties =
                    Properties().apply {
                        setProperty("behandlingId", saksbehandling.id.toString())
                    },
            )

        const val TYPE = "ferdigstillBehandling"
    }
}
