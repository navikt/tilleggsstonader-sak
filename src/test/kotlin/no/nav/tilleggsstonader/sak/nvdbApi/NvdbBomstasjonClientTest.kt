package no.nav.tilleggsstonader.sak.nvdbApi

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.absent
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.okJson
import com.github.tomakehurst.wiremock.client.WireMock.serverError
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.RestClient

class NvdbBomstasjonClientTest {
    private val server = WireMockServer(wireMockConfig().dynamicPort())

    @BeforeEach
    fun startServer() = server.start()

    @AfterEach
    fun stoppServer() = server.stop()

    @Test
    fun `henter alle sider og stopper når returnert er mindre enn sidestørrelse`() {
        stubSide(start = null, svar = side(ider = listOf(1, 2), nesteStart = "a", sidestørrelse = 2))
        stubSide(start = "a", svar = side(ider = listOf(3), nesteStart = "b", sidestørrelse = 2))

        val bomstasjoner = klient().hentAlleBomstasjonerFraNvdb()

        assertThat(bomstasjoner.map { it.id }).containsExactly(1L, 2L, 3L)
        server.verify(2, getRequestedFor(urlPathEqualTo(PATH)))
    }

    @Test
    fun `stopper når siste side er tom og gjentar markøren`() {
        stubSide(start = null, svar = side(ider = listOf(1, 2), nesteStart = "a", sidestørrelse = 2))
        stubSide(start = "a", svar = side(ider = emptyList(), nesteStart = "a", sidestørrelse = 2))

        val bomstasjoner = klient().hentAlleBomstasjonerFraNvdb()

        assertThat(bomstasjoner.map { it.id }).containsExactly(1L, 2L)
    }

    @Test
    fun `feiler når en senere side feiler`() {
        stubSide(start = null, svar = side(ider = listOf(1, 2), nesteStart = "a", sidestørrelse = 2))
        server.stubFor(get(urlPathEqualTo(PATH)).withQueryParam("start", equalTo("a")).willReturn(serverError()))

        assertThatThrownBy { klient().hentAlleBomstasjonerFraNvdb() }
            .isInstanceOf(HttpServerErrorException::class.java)
    }

    @Test
    fun `feiler når samme markør kommer tilbake etter en full side`() {
        stubSide(start = null, svar = side(ider = listOf(1, 2), nesteStart = "a", sidestørrelse = 2))
        stubSide(start = "a", svar = side(ider = listOf(3, 4), nesteStart = "a", sidestørrelse = 2))

        assertThatThrownBy { klient().hentAlleBomstasjonerFraNvdb() }
            .hasMessageContaining("samme sidemarkør")
    }

    @Test
    fun `følger ikke redirect`() {
        server.stubFor(
            get(urlPathEqualTo(PATH))
                .willReturn(aResponse().withStatus(302).withHeader("Location", "https://example.invalid/")),
        )

        assertThatThrownBy { klient().hentAlleBomstasjonerFraNvdb() }
            .hasMessageContaining("redirect")
    }

    private fun klient() = NvdbBomstasjonClient(server.baseUrl(), RestClient.builder())

    private fun stubSide(
        start: String?,
        svar: String,
    ) {
        server.stubFor(
            get(urlPathEqualTo(PATH))
                .withQueryParam("start", if (start == null) absent() else equalTo(start))
                .willReturn(okJson(svar)),
        )
    }

    private fun side(
        ider: List<Long>,
        nesteStart: String,
        sidestørrelse: Int,
    ): String {
        val objekter =
            ider.joinToString(",") { id ->
                """
                {"id":$id,
                 "egenskaper":[{"id":1,"navn":"Navn bomstasjon","verdi":"Bom $id","egenskapstype":"Tekst"}],
                 "lokasjon":{"geometri":{"wkt":"POINT Z (59.9 10.7 0.0)","srid":4326}}}
                """.trimIndent()
            }
        return """
            {"objekter":[$objekter],
             "metadata":{"returnert":${ider.size},"sidestørrelse":$sidestørrelse,
               "neste":{"start":"$nesteStart","href":"https://example.invalid/?start=$nesteStart"}}}
            """.trimIndent()
    }

    companion object {
        private const val PATH = "/vegobjekter/45"
    }
}
