package no.nav.tilleggsstonader.sak.oppfølgingskontor

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder
import com.github.tomakehurst.wiremock.client.WireMock.containing
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath
import com.github.tomakehurst.wiremock.client.WireMock.okJson
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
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
    fun `henter kun tilhørighet uten å spørre etter historikk`() {
        stubSvar(
            "KontorTilhorighet",
            """{"data":{"kontorTilhorighet":{"kontorId":"0123","kontorNavn":"Nav Test","kontorType":"ARENA"}}}""",
        )

        val resultat = klient().hentKontortilhørighet(ident)

        assertThat(resultat?.kontorId).isEqualTo("0123")
        server.verify(1, postRequestedFor(urlEqualTo("/graphql")))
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
            .hasMessageContaining("Feil i kall mot ao-oppfolgingskontor")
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
