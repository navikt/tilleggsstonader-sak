package no.nav.tilleggsstonader.sak.oppfølgingskontor

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import org.assertj.core.api.Assertions
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.cache.concurrent.ConcurrentMapCacheManager
import org.springframework.web.client.RestClientException
import java.time.ZoneOffset

class OppfølgingskontorServiceTest {
    val longCacheManager = ConcurrentMapCacheManager()
    val oppfolgingsenhetClient = mockk<OppfolgingsenhetClient>()
    val aoOppfolgingskontorClient = mockk<AoOppfolgingskontorClient>()
    val unleashService = mockk<UnleashService>()

    val service =
        OppfølgingskontorService(
            longCacheManager = longCacheManager,
            oppfolgingsenhetClient = oppfolgingsenhetClient,
            aoOppfolgingskontorClient = aoOppfolgingskontorClient,
            unleashService = unleashService,
        )

    val søkerIdent = "søker"

    @BeforeEach
    fun setUp() {
        every { unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR) } returns false
    }

    @Nested
    inner class Kontorvalgregler {
        private val gjeldende = Oppfolgingsenhet("1001", "Gjeldende kontor", "ARENA")

        @Test
        fun `velger nyeste innslag i høyest prioriterte kontortype ved ulik ID`() {
            val resultat =
                Oppfølgingskontoropplysninger(
                    gjeldende,
                    listOf(
                        innslag("2001", "ARBEIDSOPPFOLGING", 2),
                        innslag("2002", "ARENA", 3),
                        innslag("2003", "ARBEIDSOPPFOLGING", 1),
                    ),
                )

            assertThat(resultat.hentKontorForUtbetaling()).isEqualTo(Oppfolgingsenhet("2001", "2001", "ARBEIDSOPPFOLGING"))
        }

        @Test
        fun `beholder gjeldende navn og type ved lik kontor-ID`() {
            val resultat =
                Oppfølgingskontoropplysninger(gjeldende, listOf(innslag("1001", "GEOGRAFISK_TILKNYTNING", 1)))

            assertThat(resultat.hentKontorForUtbetaling()).isEqualTo(gjeldende)
        }

        @Test
        fun `bruker kontor fra tilgjengelig kilde`() {
            val fraHistorikk = Oppfølgingskontoropplysninger(null, listOf(innslag("2001", "ARENA", 1)))
            val fraTilhørighet = Oppfølgingskontoropplysninger(gjeldende, null)

            assertThat(fraHistorikk.hentKontorForUtbetaling().id).isEqualTo("2001")
            assertThat(fraTilhørighet.hentKontorForUtbetaling()).isEqualTo(gjeldende)
        }

        @Test
        fun `melder feil når begge kildene mangler kontor`() {
            val resultat = Oppfølgingskontoropplysninger(null, emptyList())

            assertThat(Assertions.catchThrowable { resultat.hentKontorForUtbetaling() })
                .isInstanceOf(IllegalStateException::class.java)
        }
    }

    @Nested
    inner class HentOppfølgingskontoropplysninger {
        private val enhet = Oppfolgingsenhet(id = "9999", navn = "NAV Testkontor", kilde = "NORG")

        @Test
        fun `kaster det opprinnelige klientunntaket`() {
            val klientfeil = RestClientException("Oppslaget feilet")
            every { unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR) } returns true
            every { aoOppfolgingskontorClient.hentKontoropplysninger(søkerIdent) } throws klientfeil

            assertThat(Assertions.catchThrowable { service.hentOppfølgingskontoropplysninger(søkerIdent) })
                .isSameAs(klientfeil)
        }

        @Test
        fun `kaster feil når oppfølgingsenhet ikke finnes`() {
            every { oppfolgingsenhetClient.hentOppfølgingsenhet(søkerIdent) } returns null

            assertThat(Assertions.catchThrowable { service.hentOppfølgingskontoropplysninger(søkerIdent) })
                .hasMessageContaining("Finner ikke oppfølgingsenhet for person")
                .isInstanceOf(IllegalStateException::class.java)
            verify(exactly = 0) { aoOppfolgingskontorClient.hentKontoropplysninger(any()) }
        }

        @Test
        fun `bytter kilde med varm cache uten å cache historikken`() {
            val tilhørighet = Kontortilhørighet("1234", "Nav Test", "ARENA")
            val innslag = Kontorhistorikkinnslag("4321", null, "ARENA", (1 januar 2026).atStartOfDay(ZoneOffset.UTC))
            val oppslag = Kontoroppslag(tilhørighet, listOf(innslag))
            var brukAo = false
            every { unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR) } answers { brukAo }
            every { oppfolgingsenhetClient.hentOppfølgingsenhet(søkerIdent) } returns enhet
            every { aoOppfolgingskontorClient.hentKontoropplysninger(søkerIdent) } returns oppslag

            val fraGammelKilde = service.hentOppfølgingskontoropplysninger(søkerIdent)
            assertThat(fraGammelKilde.nåværendeTilhørighet).isEqualTo(enhet)
            assertThat(fraGammelKilde.historikk).isNull()
            verify(exactly = 0) { aoOppfolgingskontorClient.hentKontoropplysninger(any()) }

            brukAo = true
            val fraAo = service.hentOppfølgingskontoropplysninger(søkerIdent)
            assertThat(fraAo.nåværendeTilhørighet?.id).isEqualTo("1234")
            assertThat(fraAo.historikk).containsExactly(innslag)
            service.hentOppfølgingskontoropplysninger(søkerIdent)
            verify(exactly = 1) { oppfolgingsenhetClient.hentOppfølgingsenhet(any()) }

            brukAo = false
            assertThat(service.hentOppfølgingskontoropplysninger(søkerIdent).nåværendeTilhørighet).isEqualTo(enhet)
            verify(exactly = 1) { oppfolgingsenhetClient.hentOppfølgingsenhet(søkerIdent) }
            verify(exactly = 2) { aoOppfolgingskontorClient.hentKontoropplysninger(søkerIdent) }
        }
    }

    @Nested
    inner class HentNåværendeKontor {
        @Test
        fun `henter kun tilhørighet fra ao når toggle er på`() {
            every { unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR) } returns true
            every { aoOppfolgingskontorClient.hentKontortilhørighet(søkerIdent) } returns
                Kontortilhørighet("1234", "Nav Test", "ARENA")

            assertThat(service.hentNåværendeKontor(søkerIdent)).isEqualTo(Oppfolgingsenhet("1234", "Nav Test", "ARENA"))
            verify(exactly = 0) { aoOppfolgingskontorClient.hentKontoropplysninger(any()) }
            verify(exactly = 0) { oppfolgingsenhetClient.hentOppfølgingsenhet(any()) }
        }

        @Test
        fun `returnerer null når ao ikke har tilhørighet`() {
            every { unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR) } returns true
            every { aoOppfolgingskontorClient.hentKontortilhørighet(søkerIdent) } returns null

            assertThat(service.hentNåværendeKontor(søkerIdent)).isNull()
        }

        @Test
        fun `henter fra veilarboppfolging når toggle er av`() {
            val enhet = Oppfolgingsenhet(id = "9999", navn = "NAV Testkontor", kilde = "NORG")
            every { oppfolgingsenhetClient.hentOppfølgingsenhet(søkerIdent) } returns enhet

            assertThat(service.hentNåværendeKontor(søkerIdent)).isEqualTo(enhet)
            verify(exactly = 0) { aoOppfolgingskontorClient.hentKontortilhørighet(any()) }
        }

        @Test
        fun `returnerer null når veilarboppfolging ikke har oppfølgingsenhet`() {
            every { oppfolgingsenhetClient.hentOppfølgingsenhet(søkerIdent) } returns null

            assertThat(service.hentNåværendeKontor(søkerIdent)).isNull()
        }
    }

    private fun innslag(
        id: String,
        type: String,
        dag: Int,
    ) = Kontorhistorikkinnslag(id, null, type, (dag januar 2026).atStartOfDay(ZoneOffset.UTC))
}
