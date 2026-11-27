package no.nav.tilleggsstonader.sak.opplysninger.pdl

import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningDto
import no.nav.tilleggsstonader.kontrakter.pdl.PdlGeografiskTilknytningRequest
import no.nav.tilleggsstonader.kontrakter.pdl.PdlGeografiskTilknytningVariables
import no.nav.tilleggsstonader.kontrakter.pdl.PdlHentGeografiskTilknytning
import no.nav.tilleggsstonader.libs.http.client.postForEntity
import no.nav.tilleggsstonader.libs.log.SecureLogger.secureLogger
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlAnnenForelder
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlBarn
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlBolkResponse
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlHentIdenter
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlIdentRequest
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlIdentRequestVariables
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlIdenter
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlPersonBolkRequest
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlPersonBolkRequestVariables
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlPersonKort
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlPersonRequest
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlPersonRequestVariables
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlResponse
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlSøker
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlSøkerData
import org.apache.hc.client5.http.ConnectTimeoutException
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.retry.RetryPolicy
import org.springframework.core.retry.RetryTemplate
import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate
import org.springframework.web.util.UriComponentsBuilder
import java.net.URI
import java.time.Duration

@Service
class PdlClient(
    @Value("\${clients.pdl.uri}") private val pdlUrl: URI,
    @Qualifier("azureClientCredential") private val restTemplate: RestTemplate,
    @Qualifier("tokenExchange") private val restTemplateTokenX: RestTemplate,
) {
    private val pdlUri: String = UriComponentsBuilder.fromUri(pdlUrl).pathSegment(PdlConfig.PATH_GRAPHQL).toUriString()

    fun hentSøker(personIdent: String): PdlSøker {
        val request =
            PdlPersonRequest(
                variables = PdlPersonRequestVariables(personIdent),
                query = PdlConfig.søkerQuery,
            )

        val pdlResponse = restTemplate.postForEntity<PdlResponse<PdlSøkerData>>(pdlUri, request, PdlUtil.httpHeaders)

        return feilsjekkOgReturnerData(personIdent, pdlResponse) { it.person }
    }

    fun hentBarn(barnIdenter: List<String>): Map<String, PdlBarn> {
        if (barnIdenter.isEmpty()) return emptyMap()
        val request =
            PdlPersonBolkRequest(
                variables = PdlPersonBolkRequestVariables(barnIdenter),
                query = PdlConfig.forelderBarnQuery,
            )

        val pdlResponse = restTemplate.postForEntity<PdlBolkResponse<PdlBarn>>(pdlUri, request, PdlUtil.httpHeaders)

        return feilsjekkOgReturnerData(pdlResponse)
    }

    fun hentAndreForeldre(personIdenter: List<String>): Map<String, PdlAnnenForelder> {
        if (personIdenter.isEmpty()) return emptyMap()
        val request =
            PdlPersonBolkRequest(
                variables = PdlPersonBolkRequestVariables(personIdenter),
                query = PdlConfig.annenForelderQuery,
            )
        val pdlResponse = restTemplate.postForEntity<PdlBolkResponse<PdlAnnenForelder>>(pdlUri, request, PdlUtil.httpHeaders)
        return feilsjekkOgReturnerData(pdlResponse)
    }

    fun hentPersonKortBolk(personIdenter: List<String>): Map<String, PdlPersonKort> {
        require(personIdenter.size <= 100) { "Liste med personidenter må være færre enn 100 st" }
        val request =
            PdlPersonBolkRequest(
                variables = PdlPersonBolkRequestVariables(personIdenter),
                query = PdlConfig.personBolkKortQuery,
            )
        val pdlResponse = restTemplate.postForEntity<PdlBolkResponse<PdlPersonKort>>(pdlUri, request, PdlUtil.httpHeaders)
        return feilsjekkOgReturnerData(pdlResponse)
    }

    /**
     * @param ident Ident til personen, samme hvilke type (Folkeregisterident, aktørid eller npid)
     * @return liste med personidenter (Folkeregisterident, aktørid eller npid)
     */
    fun hentPersonidenterMedSystemContext(ident: String) = hentPersonidenter(ident, restTemplate)

    fun hentPersonidenterMedSluttbrukerSinContext(ident: String) = hentPersonidenter(ident, restTemplateTokenX)

    private fun hentPersonidenter(
        ident: String,
        restTemplate: RestTemplate,
    ): PdlIdenter {
        val request =
            PdlIdentRequest(
                variables = PdlIdentRequestVariables(ident = ident, historikk = true),
                query = PdlConfig.hentIdentQuery,
            )
        val pdlResponse =
            retryVedConnectTimeout.invoke<PdlResponse<PdlHentIdenter>> {
                restTemplate.postForEntity<PdlResponse<PdlHentIdenter>>(pdlUri, request, PdlUtil.httpHeaders)
            }

        val pdlIdenter = feilsjekkOgReturnerData(ident, pdlResponse) { it.hentIdenter }

        if (pdlIdenter.identer.isEmpty()) {
            secureLogger.error("Finner ikke personidenter for personIdent i PDL $ident ")
        }
        return pdlIdenter
    }

    fun hentGeografiskTilknytning(ident: String): GeografiskTilknytningDto? {
        val request =
            PdlGeografiskTilknytningRequest(
                variables = PdlGeografiskTilknytningVariables(ident),
                query = PdlConfig.hentGeografiskTilknytningQuery,
            )

        val response = restTemplate.postForEntity<PdlResponse<PdlHentGeografiskTilknytning>>(pdlUri, request, PdlUtil.httpHeaders)

        return feilsjekkOgReturnerData(ident, response) { it.hentGeografiskTilknytning }
    }

    companion object {
        // Ved connect-timeout har forespørselen ikke nådd PDL, så det er trygt å prøve på nytt.
        // Matcher også når libs har pakket inn timeouten i en annen exception.
        private val retryVedConnectTimeout =
            RetryTemplate(
                RetryPolicy
                    .builder()
                    .includes(listOf(ConnectTimeoutException::class.java))
                    .maxRetries(1)
                    .delay(Duration.ZERO)
                    .build(),
            )
    }
}
