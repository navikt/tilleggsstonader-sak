package no.nav.tilleggsstonader.sak.opplysninger.pdl

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.okJson
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.serverError
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import no.nav.tilleggsstonader.kontrakter.felles.JsonMapperProvider.jsonMapper
import no.nav.tilleggsstonader.sak.infrastruktur.config.RetryConfig
import no.nav.tilleggsstonader.sak.util.FileUtil.readFile
import org.apache.hc.client5.http.ConnectTimeoutException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.catchThrowable
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.springframework.boot.restclient.RestTemplateBuilder
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.core.NestedExceptionUtils
import org.springframework.core.env.MapPropertySource
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.RestTemplate
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.util.function.Supplier

/**
 * Tester retry gjennom ekte Spring-oppsett ([RetryConfig]), slik at testen feiler hvis konfigurasjonen endres.
 */
class PdlClientRetryTest {
    companion object {
        lateinit var wiremockServer: WireMockServer

        @BeforeAll
        @JvmStatic
        fun initClass() {
            wiremockServer = WireMockServer(wireMockConfig().dynamicPort())
            wiremockServer.start()
        }

        @AfterAll
        @JvmStatic
        fun tearDown() {
            wiremockServer.stop()
        }
    }

    private var antallForsøk = 0

    @AfterEach
    fun tearDownEachTest() {
        wiremockServer.resetAll()
    }

    @Test
    fun `identoppslag med systemkontekst prøves på nytt ved connect-timeout`() {
        stubIdenter()

        val identer =
            medPdlClient(feilPåForsøk = mapOf(1 to ConnectTimeoutException("Connect timed out"))) {
                it.hentPersonidenterMedSystemContext("12345")
            }

        assertThat(antallForsøk).isEqualTo(2)
        assertThat(identer.identer).hasSize(2)
        // Første forsøk nådde aldri PDL
        wiremockServer.verify(1, postRequestedFor(urlEqualTo("/${PdlConfig.PATH_GRAPHQL}")))
    }

    @Test
    fun `identoppslag med sluttbrukerkontekst prøves på nytt ved connect-timeout`() {
        stubIdenter()

        val identer =
            medPdlClient(feilPåForsøk = mapOf(1 to ConnectTimeoutException("Connect timed out"))) {
                it.hentPersonidenterMedSluttbrukerSinContext("12345")
            }

        assertThat(antallForsøk).isEqualTo(2)
        assertThat(identer.identer).hasSize(2)
    }

    @Test
    fun `gir opp etter ett nytt forsøk og kaster opprinnelig feil`() {
        stubIdenter()

        val feil =
            catchThrowable {
                medPdlClient(
                    feilPåForsøk =
                        mapOf(
                            1 to ConnectTimeoutException("Connect timed out"),
                            2 to ConnectTimeoutException("Connect timed out"),
                        ),
                ) { it.hentPersonidenterMedSystemContext("12345") }
            }

        assertThat(antallForsøk).isEqualTo(2)
        assertThat(NestedExceptionUtils.getMostSpecificCause(feil)).isInstanceOf(ConnectTimeoutException::class.java)
        wiremockServer.verify(0, postRequestedFor(urlEqualTo("/${PdlConfig.PATH_GRAPHQL}")))
    }

    @Test
    fun `prøver ikke på nytt ved read-timeout`() {
        stubIdenter()

        val feil =
            catchThrowable {
                medPdlClient(feilPåForsøk = mapOf(1 to SocketTimeoutException("Read timed out"))) {
                    it.hentPersonidenterMedSystemContext("12345")
                }
            }

        assertThat(antallForsøk).isEqualTo(1)
        assertThat(NestedExceptionUtils.getMostSpecificCause(feil)).isInstanceOf(SocketTimeoutException::class.java)
    }

    @Test
    fun `prøver ikke på nytt når PDL svarer med 500`() {
        wiremockServer.stubFor(post(urlEqualTo("/${PdlConfig.PATH_GRAPHQL}")).willReturn(serverError()))

        val feil =
            catchThrowable {
                medPdlClient(feilPåForsøk = emptyMap()) { it.hentPersonidenterMedSystemContext("12345") }
            }

        assertThat(feil).isInstanceOf(HttpServerErrorException::class.java)
        assertThat(antallForsøk).isEqualTo(1)
        wiremockServer.verify(1, postRequestedFor(urlEqualTo("/${PdlConfig.PATH_GRAPHQL}")))
    }

    private fun stubIdenter() {
        wiremockServer.stubFor(
            post(urlEqualTo("/${PdlConfig.PATH_GRAPHQL}")).willReturn(okJson(readFile("pdl/hent_identer.json"))),
        )
    }

    /**
     * Henter PdlClient fra en Spring-kontekst med [RetryConfig], slik som i appen.
     * @param feilPåForsøk exception som kastes før kallet sendes, per forsøk (1-basert)
     */
    private fun <T> medPdlClient(
        feilPåForsøk: Map<Int, IOException>,
        kall: (PdlClient) -> T,
    ): T {
        val restTemplate = restTemplateSomFeiler(feilPåForsøk = feilPåForsøk)
        return AnnotationConfigApplicationContext().use { context ->
            context.environment.propertySources.addFirst(
                MapPropertySource("test", mapOf("clients.pdl.uri" to wiremockServer.baseUrl())),
            )
            context.register(RetryConfig::class.java)
            context.registerBean(
                PdlClientImpl::class.java,
                Supplier {
                    PdlClientImpl(
                        pdlUrl = URI.create(wiremockServer.baseUrl()),
                        restTemplate = restTemplate,
                        restTemplateTokenX = restTemplate,
                    )
                },
            )
            context.refresh()
            kall(context.getBean(PdlClient::class.java))
        }
    }

    private fun restTemplateSomFeiler(feilPåForsøk: Map<Int, IOException>): RestTemplate =
        RestTemplateBuilder()
            .messageConverters(JacksonJsonHttpMessageConverter(jsonMapper))
            .additionalInterceptors(
                ClientHttpRequestInterceptor { request, body, execution ->
                    antallForsøk++
                    feilPåForsøk[antallForsøk]?.let { throw it }
                    execution.execute(request, body)
                },
            ).build()
}
