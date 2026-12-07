package no.nav.tilleggsstonader.sak.opplysninger.oppgave.dto

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import no.nav.tilleggsstonader.kontrakter.felles.Tema
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgave
import no.nav.tilleggsstonader.kontrakter.oppgave.OppgaveBruker
import no.nav.tilleggsstonader.kontrakter.oppgave.OppgavePrioritet
import no.nav.tilleggsstonader.kontrakter.oppgave.StatusEnum
import no.nav.tilleggsstonader.sak.behandling.vent.ÅrsakSettPåVent
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.domain.FinnOppgaveresultatMedMetadata
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.domain.OppgaveMedMetadata
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.domain.OppgaveMetadata
import java.time.LocalDate
import java.util.Optional
import java.util.UUID

data class FinnOppgaveResponseDto(
    val antallTreffTotalt: Long,
    val oppgaver: List<OppgaveDto>,
)

fun FinnOppgaveresultatMedMetadata.tilDto() =
    FinnOppgaveResponseDto(
        antallTreffTotalt = antallTreffTotalt,
        oppgaver = this.oppgaver.map(OppgaveMedMetadata::tilDto),
    )

/**
 * Kopi av [no.nav.tilleggsstonader.kontrakter.oppgave.Oppgave] med ekstrafelt
 * * Navn
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class OppgaveDto(
    val id: Long,
    val versjon: Int,
    val bruker: OppgaveBruker?,
    val tildeltEnhetsnr: String?,
    val endretAvEnhetsnr: String?,
    val opprettetAvEnhetsnr: String?,
    val journalpostId: String?,
    val journalpostkilde: String?,
    val behandlesAvApplikasjon: String?,
    val saksreferanse: String?,
    val bnr: String?,
    val samhandlernr: String?,
    val aktoerId: String?,
    val personident: String?,
    val orgnr: String?,
    val tilordnetRessurs: String?,
    val beskrivelse: String?,
    val temagruppe: String?,
    val tema: Tema?,
    val behandlingstema: String?,
    val oppgavetype: String?,
    val behandlingstype: String?,
    val mappeId: Optional<Long>?,
    val fristFerdigstillelse: LocalDate?,
    val aktivDato: LocalDate?,
    val opprettetTidspunkt: String?,
    val opprettetAv: String?,
    val endretAv: String?,
    val ferdigstiltTidspunkt: String?,
    val endretTidspunkt: String?,
    val prioritet: OppgavePrioritet?,
    val status: StatusEnum?,
    /**
     * Ekstra felter
     */
    val navn: String?,
    val behandlingId: UUID?,
    val sendtTilTotrinnskontrollAv: String?,
    val erOpphør: Boolean?,
    val erKjøreliste: Boolean?,
    val venterPå: List<ÅrsakSettPåVent>?,
    val sattPåVentAv: String?,
    val sattPåventKommentar: String?,
) {
    constructor(
        oppgave: Oppgave,
        metadata: OppgaveMetadata?,
    ) : this(
        id = oppgave.id,
        versjon = oppgave.versjon,
        bruker = oppgave.bruker,
        tildeltEnhetsnr = oppgave.tildeltEnhetsnr,
        endretAvEnhetsnr = oppgave.endretAvEnhetsnr,
        opprettetAvEnhetsnr = oppgave.opprettetAvEnhetsnr,
        journalpostId = oppgave.journalpostId,
        journalpostkilde = oppgave.journalpostkilde,
        behandlesAvApplikasjon = oppgave.behandlesAvApplikasjon,
        saksreferanse = oppgave.saksreferanse,
        bnr = oppgave.bnr,
        samhandlernr = oppgave.samhandlernr,
        aktoerId = oppgave.aktoerId,
        personident = oppgave.personident,
        orgnr = oppgave.orgnr,
        tilordnetRessurs = oppgave.tilordnetRessurs,
        beskrivelse = oppgave.beskrivelse,
        temagruppe = oppgave.temagruppe,
        tema = oppgave.tema,
        behandlingstema = oppgave.behandlingstema,
        oppgavetype = oppgave.oppgavetype,
        behandlingstype = oppgave.behandlingstype,
        mappeId = oppgave.mappeId,
        fristFerdigstillelse = oppgave.fristFerdigstillelse,
        aktivDato = oppgave.aktivDato,
        opprettetTidspunkt = oppgave.opprettetTidspunkt,
        opprettetAv = oppgave.opprettetAv,
        endretAv = oppgave.endretAv,
        ferdigstiltTidspunkt = oppgave.ferdigstiltTidspunkt,
        endretTidspunkt = oppgave.endretTidspunkt,
        prioritet = oppgave.prioritet,
        status = oppgave.status,
        navn = metadata?.navn,
        behandlingId = metadata?.behandlingMetadata?.behandlingId,
        sendtTilTotrinnskontrollAv = metadata?.behandlingMetadata?.sendtTilTotrinnskontrollAv,
        erOpphør = metadata?.behandlingMetadata?.erOpphor,
        erKjøreliste = metadata?.behandlingMetadata?.erKjoreliste,
        venterPå = metadata?.venterPå,
        sattPåVentAv = metadata?.sattPåVentAv,
        sattPåventKommentar = metadata?.sattPåventKommentar,
    )
}

fun OppgaveMedMetadata.tilDto() = OppgaveDto(oppgave = oppgave, metadata = metadata)
