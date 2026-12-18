package no.nav.tilleggsstonader.sak.nvdbApi

import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.web.client.HttpServerErrorException

class NvdbBomstasjonRepositoryTest : IntegrationTest() {
    @Autowired
    private lateinit var repository: NvdbBomstasjonRepository

    private val bomstasjon = NvdbBomstasjon(id = 1, navn = "Bom 1", takstLitenBilRush = 32.0, lat = 59.9, lng = 10.7)

    @BeforeEach
    fun tømTabell() {
        jdbcTemplate.update("DELETE FROM nvdb_bomstasjoner", emptyMap<String, Any>())
    }

    @Test
    fun `returnerer null når ingenting er lagret`() {
        assertThat(repository.hent()).isNull()
        assertThat(repository.hentHentetTidspunkt()).isNull()
    }

    @Test
    fun `lagrer og leser datasett, også når det er eldre enn sju døgn`() {
        val hentet = (1 januar 2026).atTime(2, 0)

        repository.lagre(listOf(bomstasjon), hentet)

        val lagret = repository.hent()!!
        assertThat(lagret.bomstasjoner).containsExactly(bomstasjon)
        assertThat(lagret.hentetTidspunkt).isEqualTo(hentet)
    }

    @Test
    fun `erstatter forrige datasett`() {
        repository.lagre(listOf(bomstasjon), (1 januar 2026).atTime(2, 0))
        val ny = bomstasjon.copy(id = 2, navn = "Bom 2")
        val nyttTidspunkt = (2 januar 2026).atTime(2, 0)

        repository.lagre(listOf(ny), nyttTidspunkt)

        val lagret = repository.hent()!!
        assertThat(lagret.bomstasjoner).containsExactly(ny)
        assertThat(lagret.hentetTidspunkt).isEqualTo(nyttTidspunkt)
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM nvdb_bomstasjoner", emptyMap<String, Any>(), Int::class.java))
            .isEqualTo(1)
    }

    @Test
    fun `beholder forrige datasett når oppdatering fra NVDB feiler`() {
        val hentet = (1 januar 2026).atTime(2, 0)
        repository.lagre(listOf(bomstasjon), hentet)
        val client = mockk<NvdbBomstasjonClient>()
        every { client.hentAlleBomstasjonerFraNvdb() } throws
            HttpServerErrorException.create(HttpStatus.SERVICE_UNAVAILABLE, "", HttpHeaders(), ByteArray(0), null)

        NvdbBomstasjonOppdateringService(client, repository).oppdater()

        val lagret = repository.hent()!!
        assertThat(lagret.bomstasjoner).containsExactly(bomstasjon)
        assertThat(lagret.hentetTidspunkt).isEqualTo(hentet)
    }

    @Test
    fun `lagrer nytt datasett når oppdatering fra NVDB lykkes`() {
        val client = mockk<NvdbBomstasjonClient>()
        every { client.hentAlleBomstasjonerFraNvdb() } returns listOf(bomstasjon)

        NvdbBomstasjonOppdateringService(client, repository).oppdater()

        assertThat(repository.hent()!!.bomstasjoner).containsExactly(bomstasjon)
    }
}
