package no.nav.tilleggsstonader.sak.behandling.opprettelse

import no.nav.familie.prosessering.internal.TaskService
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.felles.gjelderDagligReise
import no.nav.tilleggsstonader.kontrakter.oppgave.OppgavePrioritet
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feilHvisIkke
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.sak.behandling.BehandlingUtil.utledBehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingKategori
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingMetode
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingRepository
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingÅrsak
import no.nav.tilleggsstonader.sak.behandling.domain.EksternBehandlingId
import no.nav.tilleggsstonader.sak.behandling.domain.EksternBehandlingIdRepository
import no.nav.tilleggsstonader.sak.behandling.domain.ÅrsakMetadata
import no.nav.tilleggsstonader.sak.behandling.historikk.BehandlingshistorikkService
import no.nav.tilleggsstonader.sak.behandling.historikk.domain.Behandlingshistorikk
import no.nav.tilleggsstonader.sak.behandling.opprettelse.OpprettBehandlingUtil.validerKanOppretteNyBehandling
import no.nav.tilleggsstonader.sak.behandling.vent.SettBehandlingPåVent
import no.nav.tilleggsstonader.sak.behandling.vent.SettBehandlingPåVentOppgaveMetadata
import no.nav.tilleggsstonader.sak.behandling.vent.SettPåVentService
import no.nav.tilleggsstonader.sak.behandling.vent.ÅrsakSettPåVent
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegUtil
import no.nav.tilleggsstonader.sak.behandlingsflyt.task.OpprettOppgaveForOpprettetBehandlingTask
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.fagsak.domain.Fagsak
import no.nav.tilleggsstonader.sak.felles.domain.FagsakId
import no.nav.tilleggsstonader.sak.infrastruktur.database.AdvisoryLockService
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.statistikk.task.BehandlingsstatistikkTask
import no.nav.tilleggsstonader.sak.util.Applikasjonsversjon
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørDagligReise
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class OpprettBehandlingService(
    private val behandlingRepository: BehandlingRepository,
    private val eksternBehandlingIdRepository: EksternBehandlingIdRepository,
    private val behandlingshistorikkService: BehandlingshistorikkService,
    private val unleashService: UnleashService,
    private val settPåVentService: SettPåVentService,
    private val taskService: TaskService,
    private val fagsakService: FagsakService,
    private val vedtakService: VedtakService,
    private val advisoryLockService: AdvisoryLockService,
) {
    @Transactional
    fun opprettBehandling(request: OpprettBehandling): Behandling =
        advisoryLockService.lockForTransaction(request.fagsakId) {
            brukerfeilHvis(request.kravMottatt != null && request.kravMottatt.isAfter(LocalDate.now())) {
                "Kan ikke sette krav mottattdato frem i tid"
            }
            feilHvisIkke(unleashService.isEnabled(Toggle.KAN_OPPRETTE_BEHANDLING)) {
                "Feature toggle for å opprette behandling er slått av"
            }

            val tidligereBehandlinger = behandlingRepository.findByFagsakId(request.fagsakId)
            val sisteIverksatteBehandling = behandlingRepository.finnSisteIverksatteBehandling(request.fagsakId)
            val forrigeBehandling = sisteIverksatteBehandling
            val behandlingType =
                when (request.forenkletBehandlingstype) {
                    ForenkletBehandlingstype.ORDINAER_BEHANDLING ->
                        utledBehandlingType(tidligereBehandlinger, behandlingÅrsak = request.behandlingsårsak)

                    ForenkletBehandlingstype.KJØRELISTE -> BehandlingType.KJØRELISTE
                }
            val fagsak = fagsakService.hentFagsak(request.fagsakId)
            brukerfeilHvis(fagsak.stønadstype == Stønadstype.REISE_ARBEID) {
                "Reise for å komme i arbeid kan ikke behandles i denne løsningen ennå"
            }

            validerKanOppretteNyBehandling(
                stønadstype = fagsak.stønadstype,
                behandlingType = behandlingType,
                tidligereBehandlinger = tidligereBehandlinger,
                sisteIverksatteBehandling = sisteIverksatteBehandling,
                sisteIverksatteBehandlingHarRammevedtakForPrivatBil =
                    harBehandlingRammevedtakForPrivatBil(
                        sisteIverksatteBehandling,
                        fagsak,
                    ),
            )

            val behandlingStatus = utledBehandlingStatus(tidligereBehandlinger)

            val behandling =
                behandlingRepository.insert(
                    Behandling(
                        fagsakId = request.fagsakId,
                        forrigeIverksatteBehandlingId = forrigeBehandling?.id,
                        type = behandlingType,
                        behandlingMetode = request.behandlingMetode,
                        steg = StegUtil.utledFørsteStegForBehandling(behandlingType, request.behandlingsårsak),
                        status = behandlingStatus,
                        resultat = BehandlingResultat.IKKE_SATT,
                        årsak = request.behandlingsårsak,
                        kravMottatt = request.kravMottatt,
                        kategori = BehandlingKategori.NASJONAL,
                        årsakMetadata = request.årsakMetadata,
                    ),
                )
            eksternBehandlingIdRepository.insert(EksternBehandlingId(behandlingId = behandling.id))

            behandlingshistorikkService.opprettHistorikkInnslag(
                behandlingshistorikk =
                    Behandlingshistorikk(
                        behandlingId = behandling.id,
                        steg = StegUtil.utledFørsteStegForBehandling(behandlingType, request.behandlingsårsak),
                        gitVersjon = Applikasjonsversjon.versjon,
                    ),
            )

            if (request.oppgaveMetadata is OpprettBehandlingOppgaveMetadata.OppgaveMetadata) {
                taskService.save(
                    OpprettOppgaveForOpprettetBehandlingTask.opprettTask(
                        OpprettOppgaveForOpprettetBehandlingTask.OpprettOppgaveTaskData(
                            behandlingId = behandling.id,
                            saksbehandler = request.oppgaveMetadata.tilordneSaksbehandler,
                            beskrivelse = request.oppgaveMetadata.beskrivelse,
                            prioritet = request.oppgaveMetadata.prioritet,
                        ),
                    ),
                )
            }

            if (behandlingStatus == BehandlingStatus.SATT_PÅ_VENT) {
                settPåVentService.settPåVent(
                    behandling.id,
                    SettBehandlingPåVent(
                        årsaker = listOf(ÅrsakSettPåVent.ANNEN_BEHANDLING),
                        frist = LocalDate.now().plusWeeks(1),
                        kommentar = "Behandlingen er automatisk satt på vent grunnet det finnes en aktiv behandling på saken",
                        oppgaveMetadata = SettBehandlingPåVentOppgaveMetadata.IkkeOppdaterOppgave,
                    ),
                )
            }

            taskService.save(
                BehandlingsstatistikkTask.opprettMottattTask(
                    behandlingId = behandling.id,
                    hendelseTidspunkt = behandling.kravMottatt?.atStartOfDay() ?: LocalDateTime.now(),
                ),
            )

            behandling
        }

    private fun utledBehandlingStatus(tidligereBehandlinger: List<Behandling>): BehandlingStatus =
        if (tidligereBehandlinger.any { it.erAktiv() }) {
            BehandlingStatus.SATT_PÅ_VENT
        } else {
            BehandlingStatus.OPPRETTET
        }

    private fun harBehandlingRammevedtakForPrivatBil(
        sisteIverksatteBehandling: Behandling?,
        fagsak: Fagsak,
    ): Boolean {
        if (sisteIverksatteBehandling == null ||
            (!fagsak.stønadstype.gjelderDagligReise())
        ) {
            return false
        }

        return vedtakService
            .hentVedtak<InnvilgelseEllerOpphørDagligReise>(sisteIverksatteBehandling.id)
            .data
            .rammevedtakPrivatBil != null
    }
}

data class OpprettBehandling(
    val fagsakId: FagsakId,
    val status: BehandlingStatus = BehandlingStatus.OPPRETTET,
    val stegType: StegType = StegType.INNGANGSVILKÅR,
    val behandlingsårsak: BehandlingÅrsak,
    val behandlingMetode: BehandlingMetode,
    val kravMottatt: LocalDate? = null,
    val årsakMetadata: ÅrsakMetadata? = null,
    val oppgaveMetadata: OpprettBehandlingOppgaveMetadata,
    val forenkletBehandlingstype: ForenkletBehandlingstype = ForenkletBehandlingstype.ORDINAER_BEHANDLING,
)

enum class ForenkletBehandlingstype {
    ORDINAER_BEHANDLING,
    KJØRELISTE,
}

sealed interface OpprettBehandlingOppgaveMetadata {
    data class OppgaveMetadata(
        val tilordneSaksbehandler: String?,
        val beskrivelse: String?,
        val prioritet: OppgavePrioritet,
    ) : OpprettBehandlingOppgaveMetadata

    data object UtenOppgave : OpprettBehandlingOppgaveMetadata
}
