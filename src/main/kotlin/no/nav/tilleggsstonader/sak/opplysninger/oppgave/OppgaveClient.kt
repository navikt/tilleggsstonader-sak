package no.nav.tilleggsstonader.sak.opplysninger.oppgave

import no.nav.tilleggsstonader.kontrakter.oppgave.FinnMappeResponseDto
import no.nav.tilleggsstonader.kontrakter.oppgave.FinnOppgaveRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.FinnOppgaveResponseDto
import no.nav.tilleggsstonader.kontrakter.oppgave.OppdatertOppgaveResponse
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgave
import no.nav.tilleggsstonader.kontrakter.oppgave.OppgaveResponse
import no.nav.tilleggsstonader.kontrakter.oppgave.OpprettOppgaveRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.OppdaterPåVentRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.SettPåVentRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.SettPåVentResponse
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.TaAvVentRequest
import no.nav.tilleggsstonader.kontrakter.oppgave.vent.TaAvVentSystemRequest
import no.nav.tilleggsstonader.libs.feil.brukerfeil
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.http.client.ProblemDetailException
import no.nav.tilleggsstonader.libs.http.client.getForEntity
import no.nav.tilleggsstonader.libs.http.client.patchForEntity
import no.nav.tilleggsstonader.libs.http.client.postForEntity
import no.nav.tilleggsstonader.libs.http.client.putForEntity
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.dto.OppdaterBehandlingstypeRequest
import no.nav.tilleggsstonader.sak.util.medContentTypeJsonUTF8
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate
import org.springframework.web.util.UriComponentsBuilder
import java.net.URI

@Component
class OppgaveClient(
    @Value("\${clients.integrasjoner.uri}") private val integrasjonerBaseUrl: URI,
    @Qualifier("azure") private val restTemplate: RestTemplate,
    @Qualifier("azureClientCredential") private val systemRestTemplate: RestTemplate,
) {
    private val oppgaveUri =
        UriComponentsBuilder
            .fromUri(integrasjonerBaseUrl)
            .pathSegment("api/oppgave")
            .build()
            .toUri()

    private val oppgaveVentUri =
        UriComponentsBuilder
            .fromUri(integrasjonerBaseUrl)
            .pathSegment("api/oppgave/vent")
            .build()
            .toUri()

    fun opprettOppgave(opprettOppgave: OpprettOppgaveRequest): Long {
        val uri = UriComponentsBuilder.fromUri(oppgaveUri).pathSegment("opprett").toUriString()

        return restTemplate
            .postForEntity<OppgaveResponse>(uri, opprettOppgave, HttpHeaders().medContentTypeJsonUTF8())
            .oppgaveId
    }

    fun finnOppgaveMedId(oppgaveId: Long): Oppgave {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveUri)
                .pathSegment("{id}")
                .encode()
                .toUriString()

        return restTemplate.getForEntity<Oppgave>(uri, uriVariables = oppgaveIdUriVariables(oppgaveId))
    }

    fun hentOppgaver(finnOppgaveRequest: FinnOppgaveRequest): FinnOppgaveResponseDto {
        val uri = UriComponentsBuilder.fromUri(oppgaveUri).pathSegment("finn").toUriString()

        return restTemplate.postForEntity<FinnOppgaveResponseDto>(
            uri,
            finnOppgaveRequest,
            HttpHeaders().medContentTypeJsonUTF8(),
        )
    }

    fun fordelOppgave(
        oppgaveId: Long,
        saksbehandler: String?,
        versjon: Int,
        endretAvEnhetsnr: String?,
    ): Oppgave {
        val uriBuilder =
            UriComponentsBuilder
                .fromUri(oppgaveUri)
                .pathSegment("{id}", "fordel")
        val uriVariables = oppgaveIdUriVariables(oppgaveId).toMutableMap()

        val queryParams = listOf("saksbehandler" to saksbehandler, "versjon" to versjon.toString(), "endretAvEnhetsnr" to endretAvEnhetsnr)
        queryParams.forEach { (key, value) ->
            if (value != null) {
                uriBuilder.queryParam(key, "{$key}")
                uriVariables[key] = value
            }
        }

        try {
            return restTemplate.postForEntity<Oppgave>(
                uriBuilder.encode().toUriString(),
                HttpHeaders().medContentTypeJsonUTF8(),
                uriVariables = uriVariables,
            )
        } catch (e: ProblemDetailException) {
            val problemDetail = e.detail.detail

            brukerfeilHvis(
                e.httpStatus == HttpStatus.FORBIDDEN || problemDetail?.contains("har ikke tilgang til", ignoreCase = true) == true,
                HttpStatus.FORBIDDEN,
            ) {
                "Bruker har ikke tilgang til enhet"
            }

            brukerfeilHvis(problemDetail?.contains("allerede er ferdigstilt", ignoreCase = true) == true) {
                "Oppgaven med id=$oppgaveId er allerede ferdigstilt. Prøv å hente oppgaver på nytt."
            }

            sjekkOgHåndtertConflict(e)
            throw e
        }
    }

    fun ferdigstillOppgave(
        oppgaveId: Long,
        endretAvEnhetsnr: String?,
    ) {
        val uriBuilder =
            UriComponentsBuilder
                .fromUri(oppgaveUri)
                .pathSegment("{id}", "ferdigstill")
        val uriVariables = oppgaveIdUriVariables(oppgaveId).toMutableMap()

        val queryParams = listOf("endretAvEnhetsnr" to endretAvEnhetsnr)
        queryParams.forEach { (key, value) ->
            if (value != null) {
                uriBuilder.queryParam(key, "{$key}")
                uriVariables[key] = value
            }
        }

        restTemplate.patchForEntity<OppgaveResponse>(uriBuilder.encode().toUriString(), "", uriVariables = uriVariables)
    }

    fun oppdaterOppgave(oppgave: Oppgave): OppdatertOppgaveResponse {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveUri)
                .pathSegment("{id}", "oppdater")
                .encode()
                .toUriString()
        try {
            val response =
                restTemplate.patchForEntity<OppdatertOppgaveResponse>(
                    uri,
                    oppgave,
                    HttpHeaders().medContentTypeJsonUTF8(),
                    oppgaveIdUriVariables(oppgave.id),
                )
            return response
        } catch (e: ProblemDetailException) {
            sjekkOgHåndtertConflict(e)
            throw e
        }
    }

    /**
     * Setter eller fjerner behandlingstype på oppgaven. behandlingstype = null fjerner verdien.
     */
    fun oppdaterBehandlingstype(
        oppgaveId: Long,
        versjon: Int,
        behandlingstype: String?,
        endretAvEnhetsnr: String?,
    ): Oppgave {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveUri)
                .pathSegment("{id}", "behandlingstype")
                .encode()
                .toUriString()

        try {
            return restTemplate.putForEntity<Oppgave>(
                uri,
                OppdaterBehandlingstypeRequest(versjon, behandlingstype, endretAvEnhetsnr),
                HttpHeaders().medContentTypeJsonUTF8(),
                oppgaveIdUriVariables(oppgaveId),
            )
        } catch (e: ProblemDetailException) {
            sjekkOgHåndtertConflict(e)
            throw e
        }
    }

    fun finnMapper(
        enhetsnummer: String,
        limit: Int,
    ): FinnMappeResponseDto {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveUri)
                .pathSegment("mappe", "sok")
                .queryParam("enhetsnr", "{enhetsnr}")
                .queryParam("limit", "{limit}")
                .encode()
                .toUriString()
        val uriVariables = mapOf("enhetsnr" to enhetsnummer, "limit" to limit)
        return restTemplate.getForEntity<FinnMappeResponseDto>(uri, uriVariables = uriVariables)
    }

    fun settPåVent(settPåVent: SettPåVentRequest): SettPåVentResponse {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveVentUri)
                .pathSegment("sett-pa-vent")
                .encode()
                .toUriString()
        return kastBrukerFeilHvisBadRequest { restTemplate.postForEntity<SettPåVentResponse>(uri, settPåVent) }
    }

    fun oppdaterPåVent(oppdaterPåVent: OppdaterPåVentRequest): SettPåVentResponse {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveVentUri)
                .pathSegment("oppdater-pa-vent")
                .encode()
                .toUriString()
        return kastBrukerFeilHvisBadRequest { restTemplate.postForEntity<SettPåVentResponse>(uri, oppdaterPåVent) }
    }

    fun taAvVent(taAvVent: TaAvVentRequest): SettPåVentResponse {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveVentUri)
                .pathSegment("ta-av-vent")
                .encode()
                .toUriString()
        return kastBrukerFeilHvisBadRequest { restTemplate.postForEntity<SettPåVentResponse>(uri, taAvVent) }
    }

    fun taAvVentSystem(request: TaAvVentSystemRequest): SettPåVentResponse {
        val uri =
            UriComponentsBuilder
                .fromUri(oppgaveVentUri)
                .pathSegment("ta-av-vent-system")
                .encode()
                .toUriString()
        return systemRestTemplate.postForEntity<SettPåVentResponse>(uri, request)
    }

    private fun <T> kastBrukerFeilHvisBadRequest(fn: () -> T): T =
        try {
            fn()
        } catch (e: ProblemDetailException) {
            sjekkOgHåndtertConflict(e)
            val detail = e.detail.detail
            brukerfeilHvis(e.httpStatus == HttpStatus.BAD_REQUEST && detail != null) {
                detail ?: "Ukjent feil"
            }
            throw e
        }

    private fun sjekkOgHåndtertConflict(e: ProblemDetailException) {
        if (e.httpStatus == HttpStatus.CONFLICT) {
            brukerfeil(
                "Oppgaven har endret seg siden du sist hentet oppgaver. For å kunne gjøre endringer må du laste inn siden på nytt",
                HttpStatus.CONFLICT,
            )
        }
    }

    private fun oppgaveIdUriVariables(oppgaveId: Long): Map<String, String> = mapOf("id" to oppgaveId.toString())
}
