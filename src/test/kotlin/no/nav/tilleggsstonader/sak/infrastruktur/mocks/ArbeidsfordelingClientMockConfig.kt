package no.nav.tilleggsstonader.sak.infrastruktur.mocks

import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.sak.arbeidsfordeling.ArbeidsfordelingClient
import no.nav.tilleggsstonader.sak.arbeidsfordeling.Arbeidsfordelingsenhet
import no.nav.tilleggsstonader.sak.arbeidsfordeling.NavKontor
import no.nav.tilleggsstonader.sak.oppfølgingskontor.AoOppfolgingskontorClient
import no.nav.tilleggsstonader.sak.oppfølgingskontor.Kontoroppslag
import no.nav.tilleggsstonader.sak.oppfølgingskontor.Kontortilhørighet
import no.nav.tilleggsstonader.sak.oppfølgingskontor.Oppfolgingsenhet
import no.nav.tilleggsstonader.sak.oppfølgingskontor.OppfolgingsenhetClient
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.context.annotation.Profile

@Configuration
@Profile("mock-arbeidsfordeling")
class ArbeidsfordelingClientMockConfig {
    @Bean
    @Primary
    fun arbedisfordelingClient() = mockk<ArbeidsfordelingClient>().apply { resetTilDefault(this) }

    @Bean
    @Primary
    fun oppfolgingsenhetClient() = mockk<OppfolgingsenhetClient>().apply { resetTilDefault(this) }

    @Bean
    @Primary
    fun aoOppfolgingskontorClient() =
        mockk<AoOppfolgingskontorClient>().apply {
            val tilhørighet = Kontortilhørighet("1014", "Nav Midt-Agder", "GEOGRAFISK_TILKNYTNING")
            every { hentKontortilhørighet(any()) } returns tilhørighet
            every { hentKontoropplysninger(any()) } returns Kontoroppslag(tilhørighet, emptyList())
        }

    companion object {
        fun resetTilDefault(client: ArbeidsfordelingClient) {
            clearMocks(client)
            every { client.finnArbeidsfordelingsenhet(any()) } returns listOf(Arbeidsfordelingsenhet("4462", "NAY Nasjonal"))
            every { client.finnNavKontorForGeografiskOmråde(any(), any(), any()) } returns NavKontor("1014") // Nav Midt-Agder
        }

        fun resetTilDefault(client: OppfolgingsenhetClient) {
            clearMocks(client)
            every { client.hentOppfølgingsenhet(any()) } returns Oppfolgingsenhet(id = "1014", navn = "Nav Midt-Agder", kilde = "NORG")
        }
    }
}
