package no.nav.tilleggsstonader.sak.behandling

import no.nav.familie.prosessering.internal.TaskService
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.brukerfeil
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.sak.behandling.BehandlingUtil.sortertEtterVedtakstidspunkt
import no.nav.tilleggsstonader.sak.behandling.BehandlingUtil.utledBehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingKategori
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingMetode
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingRepository
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus.FERDIGSTILT
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus.OPPRETTET
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus.SATT_PÅ_VENT
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus.UTREDES
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.Behandlingsjournalpost
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingsjournalpostRepository
import no.nav.tilleggsstonader.sak.behandling.domain.EksternBehandlingIdRepository
import no.nav.tilleggsstonader.sak.behandling.domain.HenlagtÅrsak
import no.nav.tilleggsstonader.sak.behandling.domain.Journalposttype
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandling.dto.HenlagtDto
import no.nav.tilleggsstonader.sak.behandling.historikk.BehandlingshistorikkService
import no.nav.tilleggsstonader.sak.behandling.historikk.domain.StegUtfall
import no.nav.tilleggsstonader.sak.behandling.vent.TaAvVentService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FagsakId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Sporbar
import no.nav.tilleggsstonader.sak.infrastruktur.database.SporbarUtils
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.SikkerhetContext
import no.nav.tilleggsstonader.sak.statistikk.task.BehandlingsstatistikkTask
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Lazy
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.LocalDate

@Service
class BehandlingService(
    private val behandlingsjournalpostRepository: BehandlingsjournalpostRepository,
    private val behandlingRepository: BehandlingRepository,
    private val eksternBehandlingIdRepository: EksternBehandlingIdRepository,
    private val behandlingshistorikkService: BehandlingshistorikkService,
    private val taskService: TaskService,
    private val unleashService: UnleashService,
    @Lazy private val taAvVentService: TaAvVentService,
) {
    private val secureLogger = LoggerFactory.getLogger("secureLogger")

    fun hentAktivIdent(behandlingId: BehandlingId): String = behandlingRepository.finnAktivIdent(behandlingId)

    fun hentEksterneIder(behandlingIder: Set<BehandlingId>) =
        behandlingIder
            .takeIf { it.isNotEmpty() }
            ?.let { behandlingRepository.finnEksterneIder(it) } ?: emptySet()

    fun finnSisteIverksatteBehandling(fagsakId: FagsakId) = behandlingRepository.finnSisteIverksatteBehandling(fagsakId)

    fun finnesIkkeFerdigstiltBehandling(fagsakId: FagsakId) = behandlingRepository.existsByFagsakIdAndStatusIsNot(fagsakId, FERDIGSTILT)

    fun finnesBehandlingSomIkkeErFerdigstiltEllerSattPåVent(fagsakId: FagsakId) =
        behandlingRepository.existsByFagsakIdAndStatusIsNotIn(fagsakId, listOf(FERDIGSTILT, SATT_PÅ_VENT))

    fun finnSisteIverksatteBehandlingMedEventuellAvslått(fagsakId: FagsakId): Behandling? =
        behandlingRepository.finnSisteIverksatteBehandling(fagsakId)
            ?: hentBehandlinger(fagsakId).lastOrNull {
                it.status == FERDIGSTILT && it.resultat != BehandlingResultat.HENLAGT
            }

    fun hentBehandlingsjournalposter(behandlingId: BehandlingId): List<Behandlingsjournalpost> =
        behandlingsjournalpostRepository.findAllByBehandlingId(behandlingId)

    fun hentBehandling(behandlingId: BehandlingId): Behandling = behandlingRepository.findByIdOrThrow(behandlingId)

    fun hentSaksbehandling(behandlingId: BehandlingId): Saksbehandling = behandlingRepository.finnSaksbehandling(behandlingId)

    fun hentSaksbehandling(eksternBehandlingId: Long): Saksbehandling = behandlingRepository.finnSaksbehandling(eksternBehandlingId)

    fun hentEksternBehandlingId(behandlingId: BehandlingId) = eksternBehandlingIdRepository.findByBehandlingId(behandlingId)

    fun hentBehandlingPåEksternId(eksternBehandlingId: Long): Behandling =
        behandlingRepository.finnMedEksternId(
            eksternBehandlingId,
        ) ?: error("Kan ikke finne behandling med eksternId=$eksternBehandlingId")

    fun oppdaterStatusPåBehandling(
        behandlingId: BehandlingId,
        status: BehandlingStatus,
    ): Behandling {
        val behandling = hentBehandling(behandlingId)
        secureLogger.info(
            "${SikkerhetContext.hentSaksbehandlerEllerSystembruker()} endrer status på behandling $behandlingId " +
                "fra ${behandling.status} til $status",
        )

        if (UTREDES == status) {
            taskService.save(BehandlingsstatistikkTask.opprettPåbegyntTask(behandlingId))
        }

        val oppdatertBehandling = behandlingRepository.update(behandling.copy(status = status))

        if (status == FERDIGSTILT && behandling.type != BehandlingType.KJØRELISTE) {
            val fagsakId = oppdatertBehandling.fagsakId
            val taAvVent = {
                taAvVentService.taAvVentEldsteBehandlingSomVenterPåAnnenBehandling(fagsakId)
            }

            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(
                    object : TransactionSynchronization {
                        override fun afterCommit() = taAvVent()
                    },
                )
            } else {
                taAvVent()
            }
        }

        return oppdatertBehandling
    }

    /**
     * TODO skal vi sette kategori på behandling?
     * Dette er noe som sendes til DVH og som brukes i statistikk.
     * Den settes for å vite om en sak gjelder EØS eller nasjonal behandling.
     */
    fun oppdaterKategoriPåBehandling(
        behandlingId: BehandlingId,
        kategori: BehandlingKategori,
    ): Behandling {
        val behandling = hentBehandling(behandlingId)
        secureLogger.info(
            "${SikkerhetContext.hentSaksbehandlerEllerSystembruker()} endrer kategori på behandling $behandlingId " +
                "fra ${behandling.kategori} til $kategori",
        )
        return behandlingRepository.update(behandling.copy(kategori = kategori))
    }

    fun oppdaterForrigeIverksatteBehandlingId(
        behandlingId: BehandlingId,
        forrigeIverksatteBehandlingId: BehandlingId,
    ): Behandling {
        val behandling = hentBehandling(behandlingId)
        behandling.status.validerKanBehandlingRedigeres()
        secureLogger.info(
            "${SikkerhetContext.hentSaksbehandlerEllerSystembruker()} endrer forrigeIverksatteBehandlingId på behandling $behandlingId " +
                "fra ${behandling.forrigeIverksatteBehandlingId} til $forrigeIverksatteBehandlingId",
        )
        return behandlingRepository.update(behandling.copy(forrigeIverksatteBehandlingId = forrigeIverksatteBehandlingId))
    }

    fun finnSisteBehandlingSomHarVedtakPåFagsaken(fagsakId: FagsakId): Behandling? =
        hentBehandlinger(fagsakId)
            .filter { it.erFerdigstilt() }
            .filterNot { it.erHenlagt() }
            .lastOrNull()

    fun oppdaterStegPåBehandling(
        behandlingId: BehandlingId,
        steg: StegType,
    ): Behandling {
        val behandling = hentBehandling(behandlingId)
        secureLogger.info(
            "${SikkerhetContext.hentSaksbehandlerEllerSystembruker()} endrer steg på behandling $behandlingId " +
                "fra ${behandling.steg} til $steg",
        )
        return behandlingRepository.update(behandling.copy(steg = steg))
    }

    fun oppdaterKravMottatt(
        behandlingId: BehandlingId,
        kravMottatt: LocalDate?,
    ): Behandling = behandlingRepository.update(hentBehandling(behandlingId).copy(kravMottatt = kravMottatt))

    fun finnesBehandlingForFagsak(fagsakId: FagsakId) = behandlingRepository.existsByFagsakId(fagsakId)

    fun finnAlleBehandlingerForFagsak(fagsakId: FagsakId): List<Behandling> = behandlingRepository.findByFagsakId(fagsakId)

    fun harÅpenKjørelisteBehandling(fagsakId: FagsakId): Boolean =
        behandlingRepository.findByFagsakId(fagsakId).any {
            it.type == BehandlingType.KJØRELISTE && !it.erFerdigstilt()
        }

    fun hentBehandlinger(fagsakId: FagsakId): List<Behandling> =
        behandlingRepository.findByFagsakId(fagsakId).sortertEtterVedtakstidspunkt()

    fun leggTilBehandlingsjournalpost(
        journalpostId: String,
        journalposttype: Journalposttype,
        behandlingId: BehandlingId,
    ) {
        behandlingsjournalpostRepository.insert(
            Behandlingsjournalpost(
                behandlingId = behandlingId,
                journalpostId = journalpostId,
                sporbar = Sporbar(),
                journalpostType = journalposttype,
            ),
        )
    }

    @Transactional
    fun henleggBehandling(
        behandlingId: BehandlingId,
        henlagt: HenlagtDto,
    ): Behandling {
        val behandling = hentBehandling(behandlingId)
        validerAtBehandlingenKanHenlegges(behandling)
        validerBegrunnelseForHenleggelse(henlagt)
        val henlagtBehandling =
            behandling.copy(
                henlagtÅrsak = henlagt.årsak,
                henlagtBegrunnelse = henlagt.begrunnelse,
                resultat = BehandlingResultat.HENLAGT,
                steg = StegType.BEHANDLING_FERDIGSTILT,
                status = FERDIGSTILT,
                vedtakstidspunkt = SporbarUtils.now(),
            )
        behandlingshistorikkService.opprettHistorikkInnslag(
            behandlingId = henlagtBehandling.id,
            stegtype = henlagtBehandling.steg,
            utfall = StegUtfall.HENLAGT,
            metadata = henlagt,
        )

        fjernFritekstFraBehandlingshistorikk(behandlingId)

        taskService.save(
            BehandlingsstatistikkTask.opprettFerdigTask(
                behandlingId = henlagtBehandling.id,
            ),
        )

        return behandlingRepository.update(henlagtBehandling)
    }

    private fun validerAtBehandlingenKanHenlegges(behandling: Behandling) {
        if (!behandling.kanHenlegges()) {
            brukerfeil(
                "Kan ikke henlegge en behandling med status ${behandling.status} for ${behandling.type}",
                HttpStatus.BAD_REQUEST,
            )
        }
    }

    private fun validerBegrunnelseForHenleggelse(henlagt: HenlagtDto) {
        brukerfeilHvis(henlagt.årsak == HenlagtÅrsak.ANNET && henlagt.begrunnelse.isNullOrBlank()) {
            "Begrunnelse må fylles ut når årsak er «Annet»"
        }
    }

    /**
     * Setter endelig resultat på behandling, setter vedtakstidspunkt på behandling
     */
    fun oppdaterResultatPåBehandling(
        behandlingId: BehandlingId,
        behandlingResultat: BehandlingResultat,
    ): Behandling {
        val behandling = hentBehandling(behandlingId)
        feilHvis(behandlingResultat == BehandlingResultat.IKKE_SATT) {
            "Må sette et endelig resultat og ikke $behandlingResultat"
        }
        feilHvis(behandling.resultat != BehandlingResultat.IKKE_SATT) {
            "Kan ikke endre resultat på behandling når resultat=${behandling.resultat}"
        }
        return behandlingRepository.update(
            behandling.copy(
                resultat = behandlingResultat,
                vedtakstidspunkt = SporbarUtils.now(),
            ),
        )
    }

    /**
     * Brukes i de tilfellene man ikke har generellt behov for behandling, men ønsker kun å sjekke om den er låst
     */
    fun behandlingErLåstForVidereRedigering(behandlingId: BehandlingId): Boolean =
        behandlingRepository.findByIdOrThrow(behandlingId).status.behandlingErLåstForVidereRedigering()

    fun fjernFritekstFraBehandlingshistorikk(behandlingId: BehandlingId) {
        behandlingshistorikkService.slettFritekstMetadataVedFerdigstillelse(behandlingId)
    }

    fun markerBehandlingSomPåbegyntHvisDenHarStatusOpprettet(behandlingId: BehandlingId) {
        val behandling = hentBehandling(behandlingId)

        return markerBehandlingSomPåbegyntHvisDenHarStatusOpprettet(
            behandlingId = behandlingId,
            behandlingStatus = behandling.status,
            behandlingSteg = behandling.steg,
        )
    }

    fun markerBehandlingSomPåbegyntHvisDenHarStatusOpprettet(
        behandlingId: BehandlingId,
        behandlingStatus: BehandlingStatus,
        behandlingSteg: StegType,
    ) {
        if (behandlingStatus == OPPRETTET) {
            oppdaterStatusPåBehandling(behandlingId, UTREDES)
            behandlingshistorikkService.opprettHistorikkInnslag(
                behandlingId = behandlingId,
                stegtype = behandlingSteg,
                utfall = StegUtfall.UTREDNING_PÅBEGYNT,
                metadata = null,
            )
        }
    }

    fun oppdaterReferanseTilForrigeIverksatteBehandlingOgOppdaterType(
        behandling: Behandling,
        forrigeIverksatteBehandlingId: BehandlingId?,
    ): Behandling {
        feilHvis(
            behandling.status.behandlingErLåstForVidereRedigering(),
        ) {
            "Kan ikke gjøre om behandling til revurdering når den har status ${behandling.status.visningsnavn()}."
        }

        return behandlingRepository.update(
            behandling.copy(
                type = utledBehandlingType(skalVæreRevurdering = true, behandlingÅrsak = behandling.årsak),
                forrigeIverksatteBehandlingId = forrigeIverksatteBehandlingId,
            ),
        )
    }

    fun oppdaterBehandlingMetode(
        behandlingId: BehandlingId,
        behandlingMetode: BehandlingMetode,
    ) {
        val behandling = hentBehandling(behandlingId)
        behandlingRepository.update(behandling.copy(behandlingMetode = behandlingMetode))
    }

    fun finnGjeldendeIverksatteBehandlingerMedRammevedtakPrivatBil() =
        behandlingRepository.finnGjeldendeIverksatteBehandlingerMedRammevedtakPrivatBil(
            stønadstyper = listOf(Stønadstype.DAGLIG_REISE_TSO, Stønadstype.DAGLIG_REISE_TSR),
        )
}
