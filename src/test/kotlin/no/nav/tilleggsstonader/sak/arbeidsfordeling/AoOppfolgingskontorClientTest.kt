package no.nav.tilleggsstonader.sak.arbeidsfordeling

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.containing
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath
import com.github.tomakehurst.wiremock.client.WireMock.okJson
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.RestClient
import java.net.URI
import java.time.Instant

class AoOppfolgingskontorClientTest {
    private val server = WireMockServer(wireMockConfig().dynamicPort())
    private val ident = "syntetisk-ident"

    @BeforeEach
    fun startServer() = server.start()

    @AfterEach
    fun stoppServer() = server.stop()

    @Test
    fun `henter tilhørighet og historikk med ident som GraphQL-variabel`() {
        stubSvar(
            "KontorTilhorighet",
            """{"data":{"kontorTilhorighet":{"kontorId":"0123","kontorNavn":"Nav Test","kontorType":"ARENA"}}}""",
        )
        stubSvar(
            "KontorHistorikk",
            """
            {"data":{"kontorHistorikk":[{"kontorId":"0456","kontorNavn":null,"kontorType":"ARBEIDSOPPFOLGING",
              "endretTidspunkt":"2026-01-01T11:34:56+01:00[Europe/Oslo]"}]}}
            """.trimIndent(),
        )

        val resultat = klient().hentKontoropplysninger(ident)

        assertThat(resultat.tilhørighet?.kontorId).isEqualTo("0123")
        val innslag = resultat.historikk.single()
        assertThat(innslag.kontorNavn).isNull()
        assertThat(innslag.endretTidspunkt.toInstant()).isEqualTo(Instant.parse("2026-01-01T10:34:56Z"))
        server.verify(2, postRequestedFor(urlEqualTo("/graphql")))
    }

    @Test
    fun `godtar null tilhørighet og tom historikk når begge oppslag lykkes`() {
        stubSvar("KontorTilhorighet", """{"data":{"kontorTilhorighet":null}}""")
        stubSvar("KontorHistorikk", """{"data":{"kontorHistorikk":[]}}""")

        val resultat = klient().hentKontoropplysninger(ident)

        assertThat(resultat.tilhørighet).isNull()
        assertThat(resultat.historikk).isEmpty()
    }

    @Test
    fun `kaster feil når historikk har GraphQL-feil selv om tilhørighet ga treff`() {
        stubSvar(
            "KontorTilhorighet",
            """{"data":{"kontorTilhorighet":{"kontorId":"0123","kontorNavn":"Nav Test","kontorType":"ARENA"}}}""",
        )
        stubSvar("KontorHistorikk", """{"data":{"kontorHistorikk":[]},"errors":[{"message":"Rå feilmelding"}]}""")

        assertThatThrownBy { klient().hentKontoropplysninger(ident) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessage("GraphQL-feil for KontorHistorikk")
    }

    @Test
    fun `henter historikk før den opprinnelige HTTP-feilen fra tilhørighet kastes`() {
        stubSvar("KontorTilhorighet", aResponse().withStatus(503).withBody("Respons fra oppstrøms tjeneste"))
        stubSvar("KontorHistorikk", """{"data":{"kontorHistorikk":[]}}""")

        assertThatThrownBy { klient().hentKontoropplysninger(ident) }
            .isInstanceOfSatisfying(HttpServerErrorException.ServiceUnavailable::class.java) {
                assertThat(it.responseBodyAsString).isEqualTo("Respons fra oppstrøms tjeneste")
            }
        server.verify(
            1,
            postRequestedFor(urlEqualTo("/graphql")).withRequestBody(matchingJsonPath("$.query", containing("query KontorHistorikk"))),
        )
    }

    @Test
    fun `lar tilgangsavslag gå foran teknisk feil fra første oppslag`() {
        stubSvar("KontorTilhorighet", aResponse().withStatus(200))
        stubSvar("KontorHistorikk", aResponse().withStatus(403))

        assertThatThrownBy { klient().hentKontoropplysninger(ident) }
            .isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("Veileder har ikke tilgang")
    }

    @Test
    fun `bevarer tilgangsavslag fra GraphQL`() {
        stubSvar("KontorTilhorighet", """{"errors":[{"message":"Bruker har ikke lov å lese kontortilhørighet på denne brukeren"}]}""")
        stubSvar("KontorHistorikk", """{"data":{"kontorHistorikk":[]}}""")

        assertThatThrownBy { klient().hentKontoropplysninger(ident) }
            .isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("Veileder har ikke tilgang")
    }

    private fun stubSvar(
        operasjon: String,
        svar: String,
    ) = stubSvar(operasjon, okJson(svar))

    private fun stubSvar(
        operasjon: String,
        svar: ResponseDefinitionBuilder,
    ) {
        server.stubFor(
            post(urlEqualTo("/graphql"))
                .withRequestBody(matchingJsonPath("$.query", containing("query $operasjon")))
                .withRequestBody(matchingJsonPath("$.variables.ident", equalTo(ident)))
                .willReturn(svar),
        )
    }

    private fun klient() = AoOppfolgingskontorClient(URI(server.baseUrl()), RestClient.builder().build())
}
