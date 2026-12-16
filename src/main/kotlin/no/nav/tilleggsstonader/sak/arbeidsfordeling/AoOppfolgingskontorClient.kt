package no.nav.tilleggsstonader.sak.arbeidsfordeling

import no.nav.security.token.support.client.core.OAuth2ClientException
import no.nav.security.token.support.core.exceptions.JwtTokenMissingException
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder
import org.springframework.boot.http.client.HttpClientSettings
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.body
import java.net.URI
import java.time.Duration
import java.time.ZonedDateTime

@Component
class AoOppfolgingskontorClient(
    @Value("\${clients.ao-oppfolgingskontor.uri}") baseUri: URI,
    @Qualifier("restClientAzure") restClient: RestClient,
) {
    private val uri = baseUri.resolve("/graphql")
    private val klient =
        restClient
            .mutate()
            .requestFactory(
                ClientHttpRequestFactoryBuilder.detect().build(
                    HttpClientSettings
                        .defaults()
                        .withConnectTimeout(Duration.ofSeconds(2))
                        .withReadTimeout(Duration.ofSeconds(3)),
                ),
            ).build()
    private val logger = LoggerFactory.getLogger(javaClass)

    fun hentKontoropplysninger(ident: String): Kontoroppslag {
        val tilhørighet = spør(ident, TILHØRIGHET) { it.kontorTilhorighet }
        val historikk =
            spør(ident, HISTORIKK) { data ->
                data.kontorHistorikk ?: throw UgyldigKontorsvar("Kontorhistorikk mangler i GraphQL-svaret")
            }

        brukerfeilHvis(
            erTilgangsavslag(tilhørighet.exceptionOrNull()) || erTilgangsavslag(historikk.exceptionOrNull()),
            HttpStatus.FORBIDDEN,
        ) {
            "Veileder har ikke tilgang til oppfølgingsenhet"
        }
        return Kontoroppslag(tilhørighet.getOrThrow(), historikk.getOrThrow())
    }

    private fun <T> spør(
        ident: String,
        operasjon: Kontoroperasjon,
        lesData: (Kontordata) -> T,
    ): Result<T> {
        val resultat =
            runCatching {
                val respons =
                    klient
                        .post()
                        .uri(uri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Kontorforespørsel(query = operasjon.query, variables = mapOf("ident" to ident)))
                        .retrieve()
                        .body<Kontorrespons>()

                when {
                    respons == null -> throw UgyldigKontorsvar("Tom GraphQL-respons for ${operasjon.navn}")
                    respons.errors.orEmpty().any { it.erTilgangsfeil() } -> throw Tilgangsavslag()
                    !respons.errors.isNullOrEmpty() -> throw UgyldigKontorsvar("GraphQL-feil for ${operasjon.navn}")
                    respons.data == null -> throw UgyldigKontorsvar("Data mangler i GraphQL-svaret for ${operasjon.navn}")
                    else -> lesData(respons.data)
                }
            }.onFailure {
                when (it) {
                    is RestClientException,
                    is OAuth2ClientException,
                    is JwtTokenMissingException,
                    is UgyldigKontorsvar,
                    is Tilgangsavslag,
                    -> Unit

                    else -> throw it
                }
            }

        return resultat
    }

    private fun erTilgangsavslag(feil: Throwable?): Boolean =
        feil is Tilgangsavslag ||
            (feil is RestClientResponseException && (feil.statusCode == HttpStatus.UNAUTHORIZED || feil.statusCode == HttpStatus.FORBIDDEN))

    private companion object {
        val TILHØRIGHET =
            Kontoroperasjon(
                "KontorTilhorighet",
                $$"""
                query KontorTilhorighet($ident: String!) {
                  kontorTilhorighet(ident: $ident) {
                    kontorId kontorNavn kontorType
                  }
                }
                """.trimIndent(),
            )
        val HISTORIKK =
            Kontoroperasjon(
                "KontorHistorikk",
                $$"""
                query KontorHistorikk($ident: String!) {
                  kontorHistorikk(ident: $ident) {
                    kontorId kontorNavn kontorType endretTidspunkt
                  }
                }
                """.trimIndent(),
            )
    }
}

class Kontoroppslag(
    val tilhørighet: Kontortilhørighet?,
    val historikk: List<Kontorhistorikkinnslag>,
)

private class Tilgangsavslag : IllegalStateException("Tilgangsavslag")

private class UgyldigKontorsvar(
    melding: String,
) : IllegalStateException(melding)

class Kontortilhørighet(
    val kontorId: String,
    val kontorNavn: String,
    val kontorType: String,
)

class Kontorhistorikkinnslag(
    val kontorId: String,
    val kontorNavn: String?,
    val kontorType: String,
    val endretTidspunkt: ZonedDateTime,
)

private class Kontoroperasjon(
    val navn: String,
    val query: String,
)

private class Kontorforespørsel(
    val query: String,
    val variables: Map<String, String>,
)

private class Kontorrespons(
    val data: Kontordata?,
    val errors: List<Kontorfeil>?,
)

private class Kontordata(
    val kontorTilhorighet: Kontortilhørighet?,
    val kontorHistorikk: List<Kontorhistorikkinnslag>?,
)

private class Kontorfeil(
    val message: String,
) {
    fun erTilgangsfeil(): Boolean =
        message.contains("Bruker har ikke lov å lese kontortilhørighet på denne brukeren") ||
            message.contains("Ikke tilgang til bruker")
}
