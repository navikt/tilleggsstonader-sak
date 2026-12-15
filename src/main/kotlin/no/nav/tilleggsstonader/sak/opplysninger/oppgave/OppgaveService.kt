package no.nav.tilleggsstonader.sak.opplysninger.oppgave

import no.nav.tilleggsstonader.kontrakter.felles.Behandlingstema
import no.nav.tilleggsstonader.kontrakter.felles.Enhet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.felles.Tema
import no.nav.tilleggsstonader.kontrakter.felles.behandlendeEnhet
import no.nav.tilleggsstonader.kontrakter.oppgave.Behandlingstype
import no.nav.tilleggsstonader.kontrakter.oppgave.FinnOppgaveRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.MappeDto
import no.nav.tilleggsstonader.kontrakter.oppgave.OppdatertOppgaveResponse
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgave
import no.nav.tilleggsstonader.kontrakter.oppgave.OppgaveBrukerType
import no.nav.tilleggsstonader.kontrakter.oppgave.OppgaveMappe
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.kontrakter.oppgave.StatusEnum
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.OppdaterPåVentRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.SettPåVentRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.SettPåVentResponse
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.TaAvVentRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.TaAvVentSystemRequest
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.libs.log.SecureLogger.secureLogger
import no.nav.tilleggsstonader.libs.spring.cache.getCachedOrLoad
import no.nav.tilleggsstonader.libs.spring.cache.getValue
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.sak.arbeidsfordeling.ArbeidsfordelingService
import no.nav.tilleggsstonader.sak.behandling.vent.SettPåVentRepository
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.SikkerhetContext
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.klage.KlageService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveUtil.skalHåndteresAvTSSak
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.domain.FinnOppgaveresultatMedMetadata
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.domain.OppdatertOppgaveHendelse
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.domain.OppgaveMedMetadata
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.domain.OppgaveMetadata
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.dto.FinnOppgaveRequestDto
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlPersonKort
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.gjeldende
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.visningsnavn
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelseService
import no.nav.tilleggsstonader.sak.util.DatoFormat
import no.nav.tilleggsstonader.sak.util.FnrUtil
import org.slf4j.LoggerFactory
import org.springframework.cache.CacheManager
import org.springframework.core.env.Environment
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class OppgaveService(
    private val oppgaveClient: OppgaveClient,
    private val fagsakService: FagsakService,
    private val oppgaveRepository: OppgaveRepository,
    private val arbeidsfordelingService: ArbeidsfordelingService,
    private val cacheManager: CacheManager,
    private val personService: PersonService,
    private val klageService: KlageService,
    private val ytelseService: YtelseService,
    private val unleashService: UnleashService,
    private val settPåVentRepository: SettPåVentRepository,
    private val environment: Environment,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun hentOppgaver(finnOppgaveRequest: FinnOppgaveRequestDto): FinnOppgaveresultatMedMetadata {
        FnrUtil.validerOptionalIdent(finnOppgaveRequest.ident)

        val visReiseArbeid = visReiseArbeid()
        if (!visReiseArbeid && finnOppgaveRequest.behandlingstema == Behandlingstema.ReiseArbeid.value) {
            return FinnOppgaveresultatMedMetadata(antallTreffTotalt = 0, oppgaver = emptyList())
        }

        val aktørId =
            finnOppgaveRequest.ident
                .takeUnless { it.isNullOrBlank() }
                ?.let { personService.hentAktørId(it) }

        val enhet = finnOppgaveRequest.enhet ?: error("Enhet er påkrevd når man søker etter oppgaver")
        val request =
            finnOppgaveRequest.tilFinnOppgaveRequest(
                aktørId,
                klarmappe = finnMappe(enhet, OppgaveMappe.KLAR),
                ventemappe = finnMappe(enhet, OppgaveMappe.PÅ_VENT),
            )
        return finnOppgaver(request, visReiseArbeid = visReiseArbeid)
    }

    fun hentOppgaverForPerson(personIdent: String): FinnOppgaveresultatMedMetadata {
        val aktørId = personService.hentAktørId(personIdent)
        val oppgaveRequest = FinnOppgaveRequest(aktørId = aktørId, tema = listOf(Tema.TSO, Tema.TSR))

        return finnOppgaver(oppgaveRequest, visReiseArbeid = visReiseArbeid())
    }

    private fun visReiseArbeid() = !environment.matchesProfiles("prod") && unleashService.isEnabled(Toggle.VIS_REISE_ARBEID)

    private fun finnOppgaver(
        request: FinnOppgaveRequest,
        visReiseArbeid: Boolean,
    ): FinnOppgaveresultatMedMetadata {
        val oppgaveResponse = oppgaveClient.hentOppgaver(request)
        val synligeOppgaver =
            if (visReiseArbeid) {
                oppgaveResponse.oppgaver
            } else {
                oppgaveResponse.oppgaver.filterNot { it.behandlingstema == Behandlingstema.ReiseArbeid.value }
            }

        val metadata = finnOppgaveMetadata(synligeOppgaver)
        return FinnOppgaveresultatMedMetadata(
            // Oppgave-API-et paginerer før filtrering. Behold totalen slik at senere sider fortsatt kan nås.
            antallTreffTotalt = oppgaveResponse.antallTreffTotalt,
            oppgaver = synligeOppgaver.map { OppgaveMedMetadata(it, metadata[it.id]) },
        )
    }

    private fun finnOppgaveMetadata(oppgave: Oppgave): OppgaveMetadata = finnOppgaveMetadata(listOf(oppgave)).values.single()

    private fun finnOppgaveMetadata(oppgaver: List<Oppgave>): Map<Long, OppgaveMetadata> {
        val personer = personService.hentPersonKortBolk(oppgaver.mapNotNull { it.ident }.distinct())
        val behandlingMetadata = finnOppgaveBehandlingMetadata(oppgaver)
        val behandlingIder =
            oppgaver
                .filterNot { Behandlingstype.erKlage(it.behandlingstype) }
                .mapNotNull { behandlingMetadata[it.id]?.behandlingId?.let(::BehandlingId) }
                .distinct()
        val aktiveVenteposter =
            if (behandlingIder.isEmpty()) {
                emptyList()
            } else {
                settPåVentRepository.finnAktivePåVentForBehandlingIder(behandlingIder)
            }
        val venteposterPerBehandling = aktiveVenteposter.associateBy { it.behandlingId }

        return oppgaver.associate { oppgave ->
            val metadata = behandlingMetadata[oppgave.id]
            val sattPåVent =
                if (Behandlingstype.erKlage(oppgave.behandlingstype)) {
                    null
                } else {
                    metadata?.behandlingId?.let { venteposterPerBehandling[BehandlingId(it)] }
                }

            oppgave.id to
                OppgaveMetadata(
                    navn = personer.visningsnavnFor(oppgave),
                    behandlingMetadata = metadata,
                    venterPå = sattPåVent?.årsaker,
                    sattPåVentAv = sattPåVent?.sporbar?.opprettetAv,
                    sattPåventKommentar = sattPåVent?.kommentar,
                )
        }
    }

    private fun finnOppgaveBehandlingMetadata(oppgaver: List<Oppgave>): Map<Long, OppgaveBehandlingMetadata> =
        finnOppgaveMetadataSak(oppgaver) + finnOppgaveMetadataKlage(oppgaver)

    private fun finnOppgaveMetadataSak(oppgaver: List<Oppgave>): Map<Long, OppgaveBehandlingMetadata> {
        val oppgaveIder = oppgaver.filterNot { Behandlingstype.erKlage(it.behandlingstype) }.map { it.id }
        return cacheManager.getCachedOrLoad("oppgaveMetadata", oppgaveIder) {
            oppgaveRepository.finnOppgaveMetadata(oppgaveIder).associateBy { it.gsakOppgaveId }
        }
    }

    private fun finnOppgaveMetadataKlage(oppgaver: List<Oppgave>): Map<Long, OppgaveBehandlingMetadata> {
        val oppgaveIder = oppgaver.filter { Behandlingstype.erKlage(it.behandlingstype) }.map { it.id }
        return cacheManager.getCachedOrLoad("oppgaveMetadataKlage", oppgaveIder) {
            klageService
                .hentBehandlingIderForOppgaveIder(oppgaveIder)
                .map { it.key to OppgaveBehandlingMetadata(gsakOppgaveId = it.key, behandlingId = it.value) }
                .toMap()
        }
    }

    @Transactional
    fun fordelOppgave(
        gsakOppgaveId: Long,
        saksbehandler: String?,
        versjon: Int,
    ): OppgaveMedMetadata {
        val finnOppgave =
            oppgaveRepository.findByGsakOppgaveId(gsakOppgaveId)
        val oppgave = hentOppgave(gsakOppgaveId)

        if (saksbehandler != null) {
            validerKanTildelesAktivitetspengerOppgave(oppgave)
        }

        finnOppgave?.let { it ->
            oppgaveRepository.update(it.copy(tilordnetSaksbehandler = saksbehandler))
        }

        val oppdatertOppgave =
            oppgaveClient.fordelOppgave(
                oppgaveId = gsakOppgaveId,
                saksbehandler = saksbehandler,
                versjon = versjon,
                endretAvEnhetsnr = oppgave.tildeltEnhetsnr, // Går ut fra at samme enhet som oppgaven er tildelt til gjør oppdatering
            )

        return medMetadata(oppdatertOppgave)
    }

    /**
     * Kun saksbehandlere med [Toggle.KAN_BEHANDLE_AKTIVITETSPENGER] kan plukke aktivitetspenger oppgaver.
     */
    private fun validerKanTildelesAktivitetspengerOppgave(oppgave: Oppgave) {
        brukerfeilHvis(
            OppgaveUtil.gjelderAktivitetspenger(oppgave.behandlingstype) &&
                !unleashService.isEnabled(Toggle.KAN_BEHANDLE_AKTIVITETSPENGER),
        ) {
            "Oppgaven gjelder aktivitetspenger og kan kun tildeles saksbehandlere som jobber med aktivitetspenger"
        }
    }

    private fun medMetadata(oppdatertOppgave: Oppgave): OppgaveMedMetadata =
        OppgaveMedMetadata(
            oppgave = oppdatertOppgave,
            metadata = finnOppgaveMetadata(oppdatertOppgave),
        )

    fun opprettOppgave(
        behandlingId: BehandlingId,
        oppgave: OpprettOppgave,
    ): Long {
        val fagsak = fagsakService.hentFagsakForBehandling(behandlingId)
        return opprettOppgave(
            personIdent = fagsak.hentAktivIdent(),
            stønadstype = fagsak.stønadstype,
            behandlingId = behandlingId,
            oppgave = oppgave,
        )
    }

    fun opprettOppgave(
        personIdent: String,
        stønadstype: Stønadstype,
        behandlingId: BehandlingId?,
        tilbakekrevingBehandlingId: String? = null,
        behandlingstype: Behandlingstype? = null,
        oppgave: OpprettOppgave,
    ): Long {
        feilHvis(oppgave.oppgavetype == Oppgavetype.BehandleSak && behandlingId == null) {
            "Må ha behandlingId når man oppretter oppgave for behandle sak"
        }
        val enhetsnummer = arbeidsfordelingService.hentNavEnhetId(personIdent, stønadstype, oppgave.oppgavetype)
        val mappeId =
            oppgave.opprettIMappe?.let { oppgaveMappe ->
                utledMappeId(
                    personIdent,
                    oppgave,
                    enhetsnummer,
                    oppgaveMappe,
                )
            }
        val opprettetOppgaveId =
            opprettOppgaveUtenÅLagreIRepository(
                personIdent,
                stønadstype,
                oppgave,
                enhetsnummer,
                mappeId,
                behandlingstype ?: utledBehandlingstype(personIdent, behandlingId, stønadstype),
            )
        val oppgave =
            OppgaveDomain(
                gsakOppgaveId = opprettetOppgaveId,
                behandlingId = behandlingId,
                tilbakekrevingBehandlingId = tilbakekrevingBehandlingId,
                type = oppgave.oppgavetype,
                tilordnetSaksbehandler = oppgave.tilordnetNavIdent,
                status = Oppgavestatus.ÅPEN,
                tildeltEnhetsnummer = enhetsnummer,
                enhetsmappeId = mappeId,
            )
        oppgaveRepository.insert(oppgave)
        return opprettetOppgaveId
    }

    /**
     * Oppgaven i Gosys er sannheten. En ny oppgave på en behandling arver markeringen fra forrige oppgave,
     * slik at manuelle rettinger følger behandlingen. Uten tidligere oppgave slås personen opp mot ung-sak.
     * Feiler oppslaget mot Gosys, opprettes ikke oppgaven.
     */
    private fun utledBehandlingstype(
        personIdent: String,
        behandlingId: BehandlingId?,
        stønadstype: Stønadstype,
    ): Behandlingstype? {
        if (stønadstype.behandlendeEnhet() === Enhet.NAV_TILTAK_OSLO) {
            return null
        }

        val gjelderForrigeOppgaveAktivitetspenger = behandlingId?.let { gjelderForrigeOppgaveAktivitetspenger(it) }
        val gjelderAktivitetspenger =
            gjelderForrigeOppgaveAktivitetspenger
                ?: if (behandlingId != null) {
                    ytelseService.harAktivitetspengerIDagEllerFremITid(personIdent)
                } else {
                    ytelseService.harAktivitetspengerIDagEllerFremITidEllerFeil(personIdent)
                }

        return if (gjelderAktivitetspenger) Behandlingstype.Aktivitetspenger else null
    }

    private fun gjelderForrigeOppgaveAktivitetspenger(behandlingId: BehandlingId): Boolean? {
        val forrigeOppgave = finnSisteBehandlingsoppgaveForBehandling(behandlingId) ?: return null
        return oppgaveClient.finnOppgaveMedId(forrigeOppgave.gsakOppgaveId).gjelderAktivitetspenger()
    }

    private fun Oppgave.gjelderAktivitetspenger() = behandlingstype == Behandlingstype.Aktivitetspenger.value

    fun oppdaterOppgave(oppgave: Oppgave): OppdatertOppgaveResponse = oppgaveClient.oppdaterOppgave(oppgave)

    fun oppdaterBehandlingstype(
        oppgave: Oppgave,
        behandlingstype: Behandlingstype?,
    ): OppgaveMedMetadata {
        val oppdatertOppgave =
            oppgaveClient.oppdaterBehandlingstype(
                oppgaveId = oppgave.id,
                versjon = oppgave.versjon,
                behandlingstype = behandlingstype?.value,
                endretAvEnhetsnr = oppgave.tildeltEnhetsnr,
            )
        return medMetadata(oppdatertOppgave)
    }

    /**
     * I de tilfeller en service ønsker å ansvare selv for lagring til [OppgaveRepository]
     */
    private fun opprettOppgaveUtenÅLagreIRepository(
        personIdent: String,
        stønadstype: Stønadstype,
        oppgave: OpprettOppgave,
        enhetsnummer: String?,
        mappeId: Long? = null,
        behandlingstype: Behandlingstype? = null,
    ): Long {
        val opprettOppgave =
            tilOpprettOppgaveRequest(
                oppgave = oppgave,
                personIdent = personIdent,
                stønadstype,
                enhetsnummer = enhetsnummer,
                mappeId = mappeId,
                behandlingstype = behandlingstype,
            )

        try {
            return oppgaveClient.opprettOppgave(opprettOppgave)
        } catch (e: Exception) {
            secureLogger.warn(
                "Feilet opprettelse av oppgave til tilordnetRessurs=${oppgave.tilordnetNavIdent} " +
                    "enhetsnummer=$enhetsnummer oppgavetype=${oppgave.oppgavetype}",
            )
            throw e
        }
    }

    /**
     * Skal plassere oppgaver vi oppretter som skal håndteres i ny saksbehandling i egen mappe
     * for at de ikke skal blandes med uplasserte som håndteres dagligen i gosys
     */
    private fun utledMappeId(
        ident: String,
        oppgave: OpprettOppgave,
        enhetsnummer: String?,
        oppgaveMappe: OppgaveMappe,
    ): Long? {
        if (!skalHåndteresAvTSSak(oppgave.oppgavetype)) {
            return null
        }
        if (enhetsnummer == null) {
            error("Mangler enhetsnummer for oppgave for ident=$ident oppgavetype=${oppgave.oppgavetype}")
        }
        return finnMappe(enhetsnummer, oppgaveMappe).id
    }

    fun hentOppgaveDomainSomIkkeErFerdigstilt(
        behandlingId: BehandlingId,
        oppgavetype: Oppgavetype,
    ): OppgaveDomain? = oppgaveRepository.findByBehandlingIdAndTypeAndStatus(behandlingId, oppgavetype, Oppgavestatus.ÅPEN)

    fun hentAktivBehandleSakOppgave(behandlingId: BehandlingId): Oppgave =
        hentOppgave(hentBehandleSakOppgaveDomainSomIkkeErFerdigstilt(behandlingId).gsakOppgaveId)

    fun hentBehandleSakOppgaveDomainSomIkkeErFerdigstilt(behandlingId: BehandlingId): OppgaveDomain =
        finnBehandleSakOppgaveDomainSomIkkeErFerdigstilt(behandlingId)
            ?: error("Finner ikke aktiv BehandleSak oppgave for behandling $behandlingId")

    fun finnBehandleSakOppgaveDomainSomIkkeErFerdigstilt(behandlingId: BehandlingId): OppgaveDomain? =
        oppgaveRepository.findByBehandlingIdAndStatusAndTypeIn(
            behandlingId = behandlingId,
            status = Oppgavestatus.ÅPEN,
            oppgavetype =
                setOf(
                    Oppgavetype.BehandleSak,
                    Oppgavetype.BehandleUnderkjentVedtak,
                    Oppgavetype.BehandleKjøreliste,
                ),
        )

    fun hentOppgave(gsakOppgaveId: Long): Oppgave = oppgaveClient.finnOppgaveMedId(gsakOppgaveId)

    fun ferdigstillBehandleOppgave(
        behandlingId: BehandlingId,
        oppgavetype: Oppgavetype,
    ) {
        val oppgave =
            oppgaveRepository.findByBehandlingIdAndTypeAndStatus(behandlingId, oppgavetype, Oppgavestatus.ÅPEN)
                ?: error("Finner ikke oppgave for behandling $behandlingId type=$oppgavetype")
        ferdigstillOppgaveOgSettOppgaveDomainTilFerdig(oppgave)
    }

    private fun ferdigstillOppgaveOgSettOppgaveDomainTilFerdig(
        oppgave: OppgaveDomain,
        endretAvEnhetsnr: String? = null,
    ) {
        ferdigstillOppgave(oppgave.gsakOppgaveId, endretAvEnhetsnr)

        oppgaveRepository.update(oppgave.copy(status = Oppgavestatus.FERDIGSTILT))
    }

    /**
     *  Forsøker å ferdigstille oppgave hvis den finnes. Hvis oppgaven er feilregistrert i oppgavesystemet vil den bli markert som ferdigstilt.
     */
    fun ferdigstillOppgaveOgsåHvisFeilregistrert(
        behandlingId: BehandlingId,
        endretAvEnhetsnr: String?,
        oppgavetype: Oppgavetype,
    ) {
        val oppgave =
            oppgaveRepository.findByBehandlingIdAndTypeAndStatus(behandlingId, oppgavetype, Oppgavestatus.ÅPEN)
        oppgave?.let {
            try {
                ferdigstillOppgaveOgSettOppgaveDomainTilFerdig(oppgave, endretAvEnhetsnr)
            } catch (e: Exception) {
                val oppgaveStatus = hentOppgave(oppgave.gsakOppgaveId).status
                if (oppgaveStatus == StatusEnum.FEILREGISTRERT) {
                    logger.warn("Ferdigstilling - oppgave=${oppgave.id} er feilregistrert. Oppdaterer OppgaveDomain")
                    oppgaveRepository.update(oppgave.copy(status = Oppgavestatus.FEILREGISTRERT))
                } else {
                    throw e
                }
            }
        }
    }

    fun ferdigstillOppgave(
        gsakOppgaveId: Long,
        endretAvEnhetsnr: String? = null,
    ) {
        logger.info("Ferdigstiller oppgave med id $gsakOppgaveId")
        oppgaveClient.ferdigstillOppgave(gsakOppgaveId, endretAvEnhetsnr)
    }

    fun finnAlleOppgaveDomainForBehandling(behandlingId: BehandlingId) = oppgaveRepository.findByBehandlingId(behandlingId)

    @Transactional
    fun oppdaterStatusPåIkkeFerdigstilteOppgaverForBehandling(behandlingId: BehandlingId) {
        finnAlleOppgaveDomainForBehandling(behandlingId)
            .filterNot { it.erFerdigstilt() || it.erIgnorert() }
            .forEach { oppgaveDomain ->
                val oppgave = oppgaveClient.finnOppgaveMedId(oppgaveDomain.gsakOppgaveId)
                oppgaveRepository.update(
                    oppgaveDomain.copy(
                        status =
                            when (oppgave.status) {
                                StatusEnum.FERDIGSTILT -> Oppgavestatus.FERDIGSTILT
                                StatusEnum.FEILREGISTRERT -> Oppgavestatus.FEILREGISTRERT
                                else -> Oppgavestatus.ÅPEN
                            },
                    ),
                )
            }
    }

    fun finnSisteBehandlingsoppgaveForBehandling(behandlingId: BehandlingId): OppgaveDomain? =
        finnAlleOppgaveDomainForBehandling(behandlingId)
            .filter { it.erBehandlingsoppgave() }
            .maxByOrNull { it.sporbar.opprettetTid }

    fun hentÅpenBehandlingsoppgave(behandlingId: BehandlingId): OppgaveDomain? =
        finnAlleOppgaveDomainForBehandling(behandlingId)
            .filter { it.erÅpen() && it.erBehandlingsoppgave() }
            .maxByOrNull { it.sporbar.opprettetTid }

    fun finnMappe(
        enhet: String,
        oppgaveMappe: OppgaveMappe,
    ) = finnMapper(enhet)
        .let { alleMapper ->
            val aktuelleMapper =
                alleMapper.filter { mappe ->
                    oppgaveMappe.navn.any { mappe.navn.endsWith(it, ignoreCase = true) }
                }
            if (aktuelleMapper.size != 1) {
                secureLogger.error("Finner ${aktuelleMapper.size} mapper for enhet=$enhet navn=$oppgaveMappe - mapper=$alleMapper")
                error("Finner ikke mapper for enhet=$enhet navn=$oppgaveMappe. Se secure logs for mer info")
            }
            aktuelleMapper.single()
        }

    fun finnMapper(enheter: List<Enhet>): List<MappeDto> = enheter.flatMap { finnMapper(it.enhetsnr) }

    private fun finnMapper(enhet: String): List<MappeDto> =
        cacheManager.getValue("oppgave-mappe", enhet) {
            logger.info("Henter mapper på nytt")
            val mappeRespons =
                oppgaveClient.finnMapper(
                    enhetsnummer = enhet,
                    limit = 1000,
                )
            if (mappeRespons.antallTreffTotalt > mappeRespons.mapper.size) {
                logger.error(
                    "Det finnes flere mapper (${mappeRespons.antallTreffTotalt}) " +
                        "enn vi har hentet ut (${mappeRespons.mapper.size}). Sjekk limit. ",
                )
            }
            mappeRespons.mapper
        }

    fun settPåVent(settPåVent: SettPåVentRequest): SettPåVentResponse {
        validerKanTildelesVedBeholdOppgave(settPåVent.oppgaveId, settPåVent.beholdOppgave)
        logger.info("Setter oppgave ${settPåVent.oppgaveId} på vent")
        return oppgaveClient.settPåVent(settPåVent)
    }

    fun oppdaterPåVent(oppdaterPåVent: OppdaterPåVentRequest): SettPåVentResponse {
        validerKanTildelesVedBeholdOppgave(oppdaterPåVent.oppgaveId, oppdaterPåVent.beholdOppgave)
        return oppgaveClient.oppdaterPåVent(oppdaterPåVent)
    }

    fun taAvVent(taAvVent: TaAvVentRequest): SettPåVentResponse {
        validerKanTildelesVedBeholdOppgave(taAvVent.oppgaveId, taAvVent.beholdOppgave)
        return oppgaveClient.taAvVent(taAvVent)
    }

    fun taAvVentSystem(request: TaAvVentSystemRequest): SettPåVentResponse = oppgaveClient.taAvVentSystem(request = request)

    /**
     * Når oppgaven beholdes tildeles den innlogget saksbehandler, så samme sperre som ved fordeling må gjelde.
     */
    private fun validerKanTildelesVedBeholdOppgave(
        oppgaveId: Long,
        beholdOppgave: Boolean,
    ) {
        if (beholdOppgave) {
            validerKanTildelesAktivitetspengerOppgave(hentOppgave(oppgaveId))
        }
    }

    private fun Map<String, PdlPersonKort>.visningsnavnFor(oppgave: Oppgave) =
        oppgave.ident
            ?.let { this[it] }
            ?.navn
            ?.gjeldende()
            ?.visningsnavn() ?: "Mangler navn"

    fun lagBeskrivelseMelding(
        endring: String,
        nåværendeBeskrivelse: String?,
    ): String {
        val innloggetSaksbehandlerIdent = SikkerhetContext.hentSaksbehandlerEllerSystembruker()
        val saksbehandlerNavn = SikkerhetContext.hentSaksbehandlerNavn(strict = false)
        val formatertDato = LocalDateTime.now().format(DatoFormat.GOSYS_DATE_TIME)

        val prefix = "--- $formatertDato $saksbehandlerNavn ($innloggetSaksbehandlerIdent) ---\n"

        return prefix + endring + nåværendeBeskrivelse?.let { "\n\n$it" }.orEmpty()
    }

    fun håndterOppdatertOppgaveHendelse(oppdatertOppgaveHendelse: OppdatertOppgaveHendelse) {
        oppgaveRepository.findByGsakOppgaveId(oppdatertOppgaveHendelse.gsakOppgaveId)?.let { oppgave ->
            if (!oppgave.erIgnorert() && !oppgave.erFerdigstilt()) { // Om satt til ignorert ønsker vi ikke oppdateringer
                oppgaveRepository.update(
                    oppgave.copy(
                        tilordnetSaksbehandler = oppdatertOppgaveHendelse.tilordnetSaksbehandler,
                        status = oppdatertOppgaveHendelse.status,
                        tildeltEnhetsnummer = oppdatertOppgaveHendelse.tildeltEnhetsnummer,
                        enhetsmappeId = oppdatertOppgaveHendelse.enhetsmappeId,
                    ),
                )
                logger.info("Oppdatert oppgave med gsakOppgaveId ${oppdatertOppgaveHendelse.gsakOppgaveId}")
            }
        }
    }
}

internal val Oppgave.ident: String?
    get() = bruker?.ident.takeIf { bruker?.type == OppgaveBrukerType.PERSON }
