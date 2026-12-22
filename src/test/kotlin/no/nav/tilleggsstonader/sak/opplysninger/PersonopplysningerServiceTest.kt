package no.nav.tilleggsstonader.sak.opplysninger

import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningDto
import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningType
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.fagsak.domain.FagsakPersonService
import no.nav.tilleggsstonader.sak.felles.domain.FagsakPersonId
import no.nav.tilleggsstonader.sak.oppfølgingskontor.Oppfolgingsenhet
import no.nav.tilleggsstonader.sak.oppfølgingskontor.OppfølgingskontorService
import no.nav.tilleggsstonader.sak.opplysninger.dto.Adressebeskyttelse
import no.nav.tilleggsstonader.sak.opplysninger.egenansatt.EgenAnsattService
import no.nav.tilleggsstonader.sak.opplysninger.fullmakt.FullmaktService
import no.nav.tilleggsstonader.sak.opplysninger.fullmakt.domain.Fullmektig
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.AdressebeskyttelseGradering
import no.nav.tilleggsstonader.sak.util.FullmektigStubs
import no.nav.tilleggsstonader.sak.util.PdlTestdataHelper.metadataGjeldende
import no.nav.tilleggsstonader.sak.util.PdlTestdataHelper.pdlSøker
import no.nav.tilleggsstonader.sak.util.PdlTestdataHelper.vergemaalEllerFremtidsfullmakt
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.Adressebeskyttelse as AdressebeskyttelsePdl

class PersonopplysningerServiceTest {
    private val fagsakPersonService = mockk<FagsakPersonService>()
    private val behandlingService = mockk<BehandlingService>()
    private val personService = mockk<PersonService>()
    private val fullmaktService = mockk<FullmaktService>()
    private val egenAnsattService = mockk<EgenAnsattService>()
    private val oppfølgingskontorService = mockk<OppfølgingskontorService>()

    private val service =
        PersonopplysningerService(
            fagsakPersonService = fagsakPersonService,
            behandlingService = behandlingService,
            personService = personService,
            fullmaktService = fullmaktService,
            egenAnsattService = egenAnsattService,
            oppfølgingskontorService = oppfølgingskontorService,
        )

    @BeforeEach
    fun setUp() {
        every { fagsakPersonService.hentAktivIdent(any()) } returns "0"
        every { behandlingService.hentAktivIdent(any()) } returns "1"
        every { personService.hentSøker(any()) } returns pdlSøker()
        every { fullmaktService.hentFullmektige(any()) } returns emptyList()
        every { egenAnsattService.erEgenAnsatt(any<String>()) } returns true
        every { personService.hentGeografiskTilknytning(any()) } returns
            GeografiskTilknytningDto(
                GeografiskTilknytningType.UTLAND,
                null,
                null,
                null,
            )
        every { oppfølgingskontorService.hentNåværendeKontor(any()) } returns
            Oppfolgingsenhet(id = "1014", navn = "Nav Midt-Agder", kilde = "NORG")
    }

    @Nested
    inner class HarVerge {
        @Test
        fun `har ikke verge hvis man ikke har noen vergemål`() {
            every { personService.hentSøker(any()) } returns pdlSøker()

            assertThat(service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random()).harVergemål).isFalse
        }

        @Test
        fun `har ikke verge hvis man kun har fremtidsfullmakt`() {
            val vergemaalEllerFremtidsfullmakt = vergemaalEllerFremtidsfullmakt(type = "stadfestetFremtidsfullmakt")
            val pdlSøker = pdlSøker(vergemaalEllerFremtidsfullmakt = listOf(vergemaalEllerFremtidsfullmakt))
            every { personService.hentSøker(any()) } returns pdlSøker

            assertThat(service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random()).harVergemål).isFalse
        }

        @Test
        fun `har verge hvis man har et vergemål`() {
            val pdlSøker = pdlSøker(vergemaalEllerFremtidsfullmakt = listOf(vergemaalEllerFremtidsfullmakt()))
            every { personService.hentSøker(any()) } returns pdlSøker

            assertThat(service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random()).harVergemål).isTrue
        }

        @Test
        fun `har fullmektig hvis det finnes gyldige fullmakter`() {
            val fullmektig = FullmektigStubs.gyldig
            every { fullmaktService.hentFullmektige(any()) } returns
                listOf(
                    Fullmektig(
                        ident = fullmektig.fullmektigIdent,
                        temaer = fullmektig.temaer,
                    ),
                )
            assertThat(service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random()).harFullmektig).isTrue
        }

        @Test
        fun `har ikke fullmektig hvis lista med fullmektige er tom`() {
            assertThat(service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random()).harFullmektig).isFalse
        }
    }

    @Nested
    inner class AdressebeskyttelseMapping {
        @Test
        fun `skal mappe status fra pdl til status`() {
            val gradering = AdressebeskyttelseGradering.FORTROLIG
            val pdlSøker = pdlSøker(adressebeskyttelse = listOf(AdressebeskyttelsePdl(gradering, metadataGjeldende)))
            every { personService.hentSøker(any()) } returns pdlSøker

            assertThat(service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random()).adressebeskyttelse)
                .isEqualTo(Adressebeskyttelse.FORTROLIG)
        }
    }

    @Nested
    inner class NavKontorMapping {
        @Test
        fun `skal returnere nav-kontor med id og navn`() {
            every { oppfølgingskontorService.hentNåværendeKontor(any()) } returns
                Oppfolgingsenhet(id = "1014", navn = "Nav Midt-Agder", kilde = "NORG")

            val result = service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random())

            assertThat(result.navKontor?.enhetId).isEqualTo("1014")
            assertThat(result.navKontor?.navn).isEqualTo("Nav Midt-Agder")
        }

        @Test
        fun `skal returnere null for nav-kontor når bruker ikke har nåværende kontor`() {
            every { oppfølgingskontorService.hentNåværendeKontor(any()) } returns null

            val result = service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random())

            assertThat(result.navKontor).isNull()
        }

        @Test
        fun `skal returnere null for nav-kontor når oppslag av kontor feiler`() {
            every { oppfølgingskontorService.hentNåværendeKontor(any()) } throws
                IllegalStateException("Finner ikke oppfølgingsenhet for person")

            val result = service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random())

            assertThat(result.navKontor).isNull()
        }

        @Test
        fun `skal returnere null for nav-kontor når enhet-id er null`() {
            every { oppfølgingskontorService.hentNåværendeKontor(any()) } returns
                Oppfolgingsenhet(id = null, navn = "Nav Ukjent", kilde = "NORG")

            val result = service.hentPersonopplysningerForFagsakPerson(FagsakPersonId.random())

            assertThat(result.navKontor).isNull()
        }
    }
}
