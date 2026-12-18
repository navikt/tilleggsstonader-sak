package no.nav.tilleggsstonader.sak.nvdbApi

import no.nav.tilleggsstonader.libs.feil.feil
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder
import org.springframework.boot.http.client.HttpClientSettings
import org.springframework.boot.http.client.HttpRedirects
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.time.Duration
import java.time.Instant

@Service
class NvdbBomstasjonClient(
    @Value("\${clients.nvdb.uri}") private val baseUrl: String,
    builder: RestClient.Builder,
) {
    private val restClient =
        builder
            .baseUrl(baseUrl)
            .defaultHeader("X-Client", "nav-tilleggsstonader-sak")
            .build()

    // Egen klient for den daglige oppdateringen, med timeouts og uten å følge redirects.
    private val oppdateringsklient =
        restClient
            .mutate()
            .requestFactory(
                ClientHttpRequestFactoryBuilder.detect().build(
                    HttpClientSettings
                        .defaults()
                        .withRedirects(HttpRedirects.DONT_FOLLOW)
                        .withConnectTimeout(Duration.ofSeconds(5))
                        .withReadTimeout(Duration.ofSeconds(30)),
                ),
            ).build()

    @Cacheable("nvdb-bomstasjoner", cacheManager = "longCache", sync = true)
    fun hentAlleBomstasjoner(): List<NvdbBomstasjon> {
        val response = nvdbKall()
        return response.objekter.mapNotNull { it.tilDomene() }
    }

    /**
     * Henter alle sider fra NVDB uten cache. Brukes av den daglige oppdateringen.
     *
     * NVDB returnerer `metadata.neste` også på siste side, med samme markør og `returnert = 0`.
     * Vi stopper derfor når `returnert < sidestørrelse`. Vi følger aldri `neste.href`, bare `neste.start` mot eget endpoint.
     */
    fun hentAlleBomstasjonerFraNvdb(): List<NvdbBomstasjon> {
        val frist = Instant.now().plus(MAKS_VARIGHET)
        val objekter = mutableListOf<NvdbObjekt>()
        var start: String? = null

        repeat(MAKS_SIDER) {
            if (Instant.now().isAfter(frist)) {
                feil("Henting av bomstasjoner fra NVDB brukte for lang tid")
            }
            val side = hentSide(start)
            objekter += side.objekter
            if (objekter.size > MAKS_OBJEKTER) {
                feil("NVDB returnerte flere enn $MAKS_OBJEKTER bomstasjoner")
            }

            val sidestørrelse = side.metadata.sidestørrelse ?: feil("NVDB-svaret mangler sidestørrelse")
            val returnert = side.metadata.returnert ?: side.objekter.size
            val nesteStart = side.metadata.neste?.start
            if (returnert < sidestørrelse || nesteStart == null) {
                return objekter.mapNotNull { it.tilDomene() }
            }
            if (nesteStart == start) {
                feil("NVDB returnerte samme sidemarkør etter en full side")
            }
            start = nesteStart
        }
        feil("NVDB returnerte flere enn $MAKS_SIDER sider med bomstasjoner")
    }

    private fun hentSide(start: String?): NvdbBomstasjonResponse =
        oppdateringsklient
            .get()
            .uri { builder ->
                builder
                    .path("/vegobjekter/45")
                    .queryParam("inkluder", "metadata,egenskaper,lokasjon")
                    .queryParam("srid", "4326")
                    .apply { if (start != null) queryParam("start", start) }
                    .build()
            }.retrieve()
            .onStatus({ it.is3xxRedirection }) { _, response ->
                feil("NVDB svarte med redirect (${response.statusCode.value()}), som vi ikke følger")
            }.body<NvdbBomstasjonResponse>()
            ?: feil("Tomt svar fra NVDB")

    private fun nvdbKall(): NvdbBomstasjonResponse =
        restClient
            .get()
            .uri { builder ->
                builder
                    .path("/vegobjekter/45")
                    .queryParam("inkluder", "metadata,egenskaper,lokasjon")
                    .queryParam("srid", "4326")
                    .build()
            }.retrieve()
            .body<NvdbBomstasjonResponse>()!!

    companion object {
        private const val MAKS_SIDER = 50
        private const val MAKS_OBJEKTER = 5_000
        private val MAKS_VARIGHET = Duration.ofMinutes(5)
    }
}
