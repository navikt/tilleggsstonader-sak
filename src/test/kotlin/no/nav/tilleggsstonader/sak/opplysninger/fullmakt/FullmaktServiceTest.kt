package no.nav.tilleggsstonader.sak.opplysninger.fullmakt

import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.kontrakter.fullmakt.FullmektigDto
import no.nav.tilleggsstonader.sak.opplysninger.fullmakt.domain.Fullmektig
import no.nav.tilleggsstonader.sak.util.FullmektigStubs
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class FullmaktServiceTest {
    private val mockFullmaktClient = mockk<FullmaktClient>()
    private val serviceUnderTest = FullmaktService(fullmaktClient = mockFullmaktClient)

    @Test
    fun `returnerer tom liste når personen ikke har aktive fullmaktsforhold`() {
        mockFullmektigeRespons(fullmakter = emptyList())
        val resultat = serviceUnderTest.hentFullmektige(fullmaktsgiversIdent = dummyIdent)
        assertThat(resultat).isEmpty()
    }

    @Test
    fun `hentFullmektige tar bare med fullmakter med Tilleggsstønad-tema`() {
        mockFullmektigeRespons(fullmakter = listOf(FullmektigStubs.ikkeRelevantTema, FullmektigStubs.medFlereTemaer))
        val resultat = serviceUnderTest.hentFullmektige(fullmaktsgiversIdent = dummyIdent)
        val fullmektig = FullmektigStubs.medFlereTemaer
        assertThat(resultat).containsExactly(
            Fullmektig(
                ident = fullmektig.fullmektigIdent,
                temaer = fullmektig.temaer,
            ),
        )
    }

    @Test
    fun `filtrerer bort fullmaktsforhold uten lesetemaer`() {
        mockFullmektigeRespons(fullmakter = listOf(FullmektigStubs.gyldig.copy(temaer = emptyList())))

        assertThat(serviceUnderTest.hentFullmektige(fullmaktsgiversIdent = dummyIdent)).isEmpty()
    }

    private fun mockFullmektigeRespons(fullmakter: List<FullmektigDto>) {
        every { mockFullmaktClient.hentFullmektige(any()) } returns (fullmakter)
    }
}

private val dummyIdent = FullmektigStubs.gyldig.fullmektigIdent
