package no.nav.tilleggsstonader.sak.oppfølgingskontor

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder
import org.springframework.boot.http.client.HttpClientSettings
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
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

    fun hentKontortilhørighet(ident: String): Kontortilhørighet? = spør(ident, TILHØRIGHET) { it.kontorTilhorighet }

    fun hentKontoropplysninger(ident: String): Kontoroppslag {
        val tilhørighet = hentKontortilhørighet(ident)
        val historikk =
            spør(ident, HISTORIKK) { data ->
                data.kontorHistorikk ?: throw UgyldigKontorsvar("Kontorhistorikk mangler i GraphQL-svaret")
            }

        return Kontoroppslag(tilhørighet, historikk)
    }

    private fun <T> spør(
        ident: String,
        operasjon: Kontoroperasjon,
        lesData: (Kontordata) -> T,
    ): T {
        val respons =
            klient
                .post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Kontorforespørsel(query = operasjon.query, variables = mapOf("ident" to ident)))
                .retrieve()
                .body<Kontorrespons>()

        if (respons?.data == null) {
            error("Tom GraphQL-respons for ${operasjon.navn}")
        } else if (!respons.errors.isNullOrEmpty()) {
            error("Feil i kall mot ao-oppfolgingskontor: ${respons.errors}")
        }

        return lesData(respons.data)
    }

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
)
