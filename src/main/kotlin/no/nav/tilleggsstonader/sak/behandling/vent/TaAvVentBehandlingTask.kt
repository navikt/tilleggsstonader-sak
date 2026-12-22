package no.nav.tilleggsstonader.sak.behandling.vent

import no.nav.familie.prosessering.AsyncTaskStep
import no.nav.familie.prosessering.TaskStepBeskrivelse
import no.nav.familie.prosessering.domene.Task
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FagsakId
import org.springframework.stereotype.Service
import java.util.Properties

@Service
@TaskStepBeskrivelse(
    taskStepType = TaAvVentBehandlingTask.TYPE,
    maxAntallFeil = 50,
    settTilManuellOppfølgning = true,
    triggerTidVedFeilISekunder = 15 * 60L,
    beskrivelse = "Ta behandling som venter på annen behandling av vent.",
)
class TaAvVentBehandlingTask(
    private val taAvVentService: TaAvVentService,
) : AsyncTaskStep {
    override fun doTask(task: Task) {
        val fagsakId = FagsakId.fromString(task.metadata["fagsakId"] as String)
        taAvVentService.taNesteBehandlingPåFagsakSomVenterPåAnnenBehandlingAvVent(fagsakId)
    }

    companion object {
        const val TYPE = "taAvVentBehandling"

        // Bind tasken til én behandling, slik at retry ikke frigir neste behandling i køen.
        fun opprettTask(
            fagsakId: FagsakId,
            utløsendeBehandlingId: BehandlingId,
        ): Task =
            Task(
                type = TYPE,
                payload = "$fagsakId-$utløsendeBehandlingId",
                properties =
                    Properties().apply {
                        setProperty("fagsakId", fagsakId.toString())
                        setProperty("utløsendeBehandlingId", utløsendeBehandlingId.toString())
                    },
            )
    }
}
