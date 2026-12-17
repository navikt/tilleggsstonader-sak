package no.nav.tilleggsstonader.sak.arbeidsfordeling

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Enhet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningDto
import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningType
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.opplysninger.egenansatt.EgenAnsatt
import no.nav.tilleggsstonader.sak.opplysninger.egenansatt.EgenAnsattService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.domain.AdressebeskyttelseForPersonMedRelasjoner
import no.nav.tilleggsstonader.sak.opplysninger.pdl.domain.AdressebeskyttelseForPersonUtenRelasjoner
import no.nav.tilleggsstonader.sak.opplysninger.pdl.domain.PersonMedAdresseBeskyttelse
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.AdressebeskyttelseGradering
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.tilDiskresjonskode
import org.assertj.core.api.Assertions
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.cache.concurrent.ConcurrentMapCacheManager
import org.springframework.web.client.RestClientException
import java.time.ZoneOffset

class ArbeidsfordelingServiceTest {
    val cacheManager = ConcurrentMapCacheManager()
    val longCacheManager = ConcurrentMapCacheManager()
    val personService = mockk<PersonService>()
    val egenAnsattService = mockk<EgenAnsattService>()
    val arbeidsfordelingClient = mockk<ArbeidsfordelingClient>()
    val oppfolgingsenhetClient = mockk<OppfolgingsenhetClient>()
    val aoOppfolgingskontorClient = mockk<AoOppfolgingskontorClient>()
    val unleashService = mockk<UnleashService>()

    val service =
        ArbeidsfordelingService(
            cacheManager = cacheManager,
            longCacheManager = longCacheManager,
            arbeidsfordelingClient = arbeidsfordelingClient,
            oppfolgingsenhetClient = oppfolgingsenhetClient,
            personService = personService,
            egenAnsattService = egenAnsattService,
            aoOppfolgingskontorClient = aoOppfolgingskontorClient,
            unleashService = unleashService,
        )

    val søkerIdent = "søker"
    val annenForeldreIdent = "annenForeldre"
    val barnIdent = "barnIdent"

    val kritierieSlot = slot<ArbeidsfordelingKriterie>()
    val slotEgenAnsatt = slot<Set<String>>()

    @BeforeEach
    fun setUp() {
        kritierieSlot.clear()
        slotEgenAnsatt.clear()
        every { unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR) } returns false

        every { arbeidsfordelingClient.finnArbeidsfordelingsenhet(capture(kritierieSlot)) } answers {
            val diskresjonskodeStrengtFortrolig = AdressebeskyttelseGradering.STRENGT_FORTROLIG.tilDiskresjonskode()
            val kriterie = firstArg<ArbeidsfordelingKriterie>()
            if (kriterie.diskresjonskode == diskresjonskodeStrengtFortrolig) {
                listOf(Arbeidsfordelingsenhet(Enhet.VIKAFOSSEN.enhetsnr, "vikafossen"))
            } else {
                listOf(Arbeidsfordelingsenhet(Enhet.NAV_ARBEID_OG_YTELSER_TILLEGGSSTØNAD.enhetsnr, "nay"))
            }
        }
        val geografiskTilknytning =
            GeografiskTilknytningDto(GeografiskTilknytningType.KOMMUNE, "kommune", "bydel", "land")
        every { personService.hentGeografiskTilknytning(søkerIdent) } returns geografiskTilknytning
        every { egenAnsattService.erEgenAnsatt(capture(slotEgenAnsatt)) } answers {
            firstArg<Set<String>>().associateWith { EgenAnsatt(it, false) }
        }
    }

    @Nested
    inner class Kontorvalgregler {
        private val gjeldende = Oppfolgingsenhet("1001", "Gjeldende kontor", "ARENA")

        @Test
        fun `velger nyeste innslag i høyest prioriterte kontortype ved ulik ID`() {
            val resultat =
                BrukersNavKontor(
                    gjeldende,
                    listOf(
                        innslag("2001", "ARBEIDSOPPFOLGING", 2),
                        innslag("2002", "ARENA", 3),
                        innslag("2003", "ARBEIDSOPPFOLGING", 1),
                    ),
                )

            assertThat(resultat.finnNåværendeNavKontor()).isEqualTo(Oppfolgingsenhet("2001", "2001", "ARBEIDSOPPFOLGING"))
        }

        @Test
        fun `beholder gjeldende navn og type ved lik kontor-ID`() {
            val resultat =
                BrukersNavKontor(gjeldende, listOf(innslag("1001", "GEOGRAFISK_TILKNYTNING", 1)))

            assertThat(resultat.finnNåværendeNavKontor()).isEqualTo(gjeldende)
        }

        @Test
        fun `bruker kontor fra tilgjengelig kilde`() {
            val fraHistorikk = BrukersNavKontor(null, listOf(innslag("2001", "ARENA", 1)))
            val fraTilhørighet = BrukersNavKontor(gjeldende, null)

            assertThat(fraHistorikk.finnNåværendeNavKontor().id).isEqualTo("2001")
            assertThat(fraTilhørighet.finnNåværendeNavKontor()).isEqualTo(gjeldende)
        }

        @Test
        fun `melder feil når begge kildene mangler kontor`() {
            val resultat = BrukersNavKontor(null, emptyList())

            assertThat(Assertions.catchThrowable { resultat.finnNåværendeNavKontor() })
                .isInstanceOf(IllegalStateException::class.java)
        }

        private fun innslag(
            id: String,
            type: String,
            dag: Int,
        ) = Kontorhistorikkinnslag(id, null, type, (dag januar 2026).atStartOfDay(ZoneOffset.UTC))
    }

    @AfterEach
    fun tearDown() {
        cacheManager.cacheNames.stream().forEach { cacheManager.getCache(it)?.clear() }
    }

    @Nested
    inner class Adressebeskyttelse {
        @Test
        fun `skal bruke adressebeskyttelse til søker hvis den er den høyeste`() {
            every { personService.hentAdressebeskyttelseForPersonOgRelasjoner(søkerIdent) } returns
                lagPersonMedRelasjoner(graderingSøker = AdressebeskyttelseGradering.STRENGT_FORTROLIG)

            service.hentNavEnhet(søkerIdent, Stønadstype.BARNETILSYN)

            assertThat(kritierieSlot.captured.diskresjonskode).isEqualTo("SPSF")
        }

        @Test
        fun `skal bruke adressebeskyttelse til barn hvis den er den høyeste`() {
            every { personService.hentAdressebeskyttelseForPersonOgRelasjoner(søkerIdent) } returns
                lagPersonMedRelasjoner(graderingBarn = AdressebeskyttelseGradering.FORTROLIG)

            service.hentNavEnhet(søkerIdent, Stønadstype.BARNETILSYN)

            assertThat(kritierieSlot.captured.diskresjonskode).isEqualTo("SPFO")
        }

        @Test
        fun `skal bruke adressebeskyttelse til annen foreldre hvis den er den høyeste`() {
            every { personService.hentAdressebeskyttelseForPersonOgRelasjoner(søkerIdent) } returns
                lagPersonMedRelasjoner(graderingBarn = AdressebeskyttelseGradering.STRENGT_FORTROLIG_UTLAND)

            service.hentNavEnhet(søkerIdent, Stønadstype.BARNETILSYN)

            assertThat(kritierieSlot.captured.diskresjonskode).isEqualTo("SPSF")
        }

        @Test
        fun `skal hente adressebeskyttelse for barn og andre foreldre for pass av barn då de er parter på saken`() {
            every { personService.hentAdressebeskyttelseForPersonOgRelasjoner(søkerIdent) } returns
                lagPersonMedRelasjoner()

            service.hentNavEnhet(søkerIdent, Stønadstype.BARNETILSYN)

            verify(exactly = 1) { personService.hentAdressebeskyttelseForPersonOgRelasjoner(any()) }
            verify(exactly = 0) { personService.hentAdressebeskyttelse(any()) }
        }

        @Test
        fun `skal hente adressebeskyttelse for roah og andre foreldre for pass av barn då de er parter på saken`() {
            every { personService.hentAdressebeskyttelseForPersonOgRelasjoner(søkerIdent) } returns
                lagPersonMedRelasjoner()

            service.hentNavEnhet(søkerIdent, Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO)

            verify(exactly = 1) { personService.hentAdressebeskyttelseForPersonOgRelasjoner(any()) }
            verify(exactly = 0) { personService.hentAdressebeskyttelse(any()) }
        }

        @Test
        fun `skal kun hente adressebeskyttelse for søker hvis stønaden ikke gjelder barn`() {
            every { personService.hentAdressebeskyttelse(søkerIdent) } returns lagPersonUtenRelasjoner()

            service.hentNavEnhet(søkerIdent, Stønadstype.LÆREMIDLER)

            verify(exactly = 0) { personService.hentAdressebeskyttelseForPersonOgRelasjoner(any()) }
            verify(exactly = 1) { personService.hentAdressebeskyttelse(any()) }
        }
    }

    @Nested
    inner class HentNavEnhetCache {
        @Test
        fun `skal cachea svar fra arbeidsfordeling`() {
            every { personService.hentAdressebeskyttelse(søkerIdent) } returns lagPersonUtenRelasjoner()

            service.hentNavEnhet(søkerIdent, Stønadstype.LÆREMIDLER)
            service.hentNavEnhet(søkerIdent, Stønadstype.LÆREMIDLER)

            verify(exactly = 1) { arbeidsfordelingClient.finnArbeidsfordelingsenhet(any()) }
        }

        @Test
        fun `skal ikke bruke cache for ny stønadstype`() {
            every { personService.hentAdressebeskyttelseForPersonOgRelasjoner(søkerIdent) } returns
                lagPersonMedRelasjoner(graderingBarn = AdressebeskyttelseGradering.STRENGT_FORTROLIG)
            every { personService.hentAdressebeskyttelse(søkerIdent) } returns lagPersonUtenRelasjoner()

            val arbeidsfordelingPassAvBarn = service.hentNavEnhet(søkerIdent, Stønadstype.BARNETILSYN)
            val arbeidsfordelingLæremidler = service.hentNavEnhet(søkerIdent, Stønadstype.LÆREMIDLER)

            assertThat(arbeidsfordelingPassAvBarn?.enhetNr).isEqualTo(Enhet.VIKAFOSSEN.enhetsnr)
            assertThat(arbeidsfordelingLæremidler?.enhetNr).isEqualTo(Enhet.NAV_ARBEID_OG_YTELSER_TILLEGGSSTØNAD.enhetsnr)

            verify(exactly = 2) { arbeidsfordelingClient.finnArbeidsfordelingsenhet(any()) }
        }
    }

    @Nested
    inner class EgenAnsatt {
        @Test
        fun `skal kontrollere egenAnsatt til bruker og annen foreldre`() {
            every { personService.hentAdressebeskyttelseForPersonOgRelasjoner(søkerIdent) } returns
                lagPersonMedRelasjoner()

            service.hentNavEnhet(søkerIdent, Stønadstype.BARNETILSYN)

            assertThat(slotEgenAnsatt.captured)
                .containsExactlyInAnyOrder(søkerIdent, annenForeldreIdent)
        }
    }

    @Nested
    inner class HentBrukersNavKontor {
        private val enhet = Oppfolgingsenhet(id = "9999", navn = "NAV Testkontor", kilde = "NORG")

        @Test
        fun `kaster det opprinnelige klientunntaket`() {
            val klientfeil = RestClientException("Oppslaget feilet")
            every { unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR) } returns true
            every { aoOppfolgingskontorClient.hentKontoropplysninger(søkerIdent) } throws klientfeil

            assertThat(Assertions.catchThrowable { service.hentBrukersNavKontor(søkerIdent) })
                .isSameAs(klientfeil)
        }

        @Test
        fun `kaster feil når oppfølgingsenhet ikke finnes`() {
            every { oppfolgingsenhetClient.hentOppfølgingsenhet(søkerIdent) } returns null

            assertThat(Assertions.catchThrowable { service.hentBrukersNavKontor(søkerIdent) })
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

            val fraGammelKilde = service.hentBrukersNavKontor(søkerIdent)
            assertThat(fraGammelKilde.nåværendeTilhørighet).isEqualTo(enhet)
            assertThat(fraGammelKilde.historikk).isNull()
            verify(exactly = 0) { aoOppfolgingskontorClient.hentKontoropplysninger(any()) }
            verify(exactly = 0) { arbeidsfordelingClient.finnNavKontorForGeografiskOmråde(any(), any(), any()) }

            brukAo = true
            val fraAo = service.hentBrukersNavKontor(søkerIdent)
            assertThat(fraAo.nåværendeTilhørighet?.id).isEqualTo("1234")
            assertThat(fraAo.historikk).containsExactly(innslag)
            service.hentBrukersNavKontor(søkerIdent)
            verify(exactly = 1) { oppfolgingsenhetClient.hentOppfølgingsenhet(any()) }

            brukAo = false
            assertThat(service.hentBrukersNavKontor(søkerIdent).nåværendeTilhørighet).isEqualTo(enhet)
            verify(exactly = 1) { oppfolgingsenhetClient.hentOppfølgingsenhet(søkerIdent) }
            verify(exactly = 2) { aoOppfolgingskontorClient.hentKontoropplysninger(søkerIdent) }
        }
    }

    private fun lagPersonMedRelasjoner(
        graderingSøker: AdressebeskyttelseGradering = AdressebeskyttelseGradering.UGRADERT,
        graderingBarn: AdressebeskyttelseGradering = AdressebeskyttelseGradering.UGRADERT,
        graderingAnnenForelder: AdressebeskyttelseGradering = AdressebeskyttelseGradering.UGRADERT,
    ): AdressebeskyttelseForPersonMedRelasjoner =
        AdressebeskyttelseForPersonMedRelasjoner(
            søker = PersonMedAdresseBeskyttelse(søkerIdent, graderingSøker),
            barn = listOf(PersonMedAdresseBeskyttelse(barnIdent, graderingBarn)),
            andreForeldre = listOf(PersonMedAdresseBeskyttelse(annenForeldreIdent, graderingAnnenForelder)),
        )

    private fun lagPersonUtenRelasjoner(
        graderingSøker: AdressebeskyttelseGradering = AdressebeskyttelseGradering.UGRADERT,
    ): AdressebeskyttelseForPersonUtenRelasjoner =
        AdressebeskyttelseForPersonUtenRelasjoner(
            søker = PersonMedAdresseBeskyttelse(søkerIdent, graderingSøker),
        )
}
