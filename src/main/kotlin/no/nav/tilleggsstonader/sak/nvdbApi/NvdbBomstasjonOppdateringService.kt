package no.nav.tilleggsstonader.sak.nvdbApi

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClientResponseException
import java.time.Duration
import java.time.LocalDateTime

@Service
class NvdbBomstasjonOppdateringService(
    private val nvdbBomstasjonClient: NvdbBomstasjonClient,
    private val nvdbBomstasjonRepository: NvdbBomstasjonRepository,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun harLagredeBomstasjoner(): Boolean = nvdbBomstasjonRepository.hentHentetTidspunkt() != null

    /**
     * Henter alle bomstasjoner fra NVDB og erstatter lagret datasett.
     * Ved feil beholdes forrige datasett, og vi logger en warning.
     */
    fun oppdater() {
        val bomstasjoner =
            try {
                nvdbBomstasjonClient.hentAlleBomstasjonerFraNvdb()
            } catch (e: Exception) {
                loggFeil(e)
                return
            }
        nvdbBomstasjonRepository.lagre(bomstasjoner, LocalDateTime.now())
        logger.info("Oppdaterte bomstasjoner fra NVDB antall=${bomstasjoner.size}")
    }

    // Logger ikke e.message eller svarkropp, siden de kan inneholde data fra NVDB.
    private fun loggFeil(e: Exception) {
        val httpStatus = (e as? RestClientResponseException)?.statusCode?.value()
        val alderTimer =
            nvdbBomstasjonRepository
                .hentHentetTidspunkt()
                ?.let { Duration.between(it, LocalDateTime.now()).toHours() }
        logger.warn(
            "Feilet oppdatering av bomstasjoner fra NVDB " +
                "feiltype=${e.javaClass.simpleName} httpStatus=$httpStatus " +
                "alderLagretDatasettTimer=${alderTimer ?: "ingen lagret"}",
        )
    }
}
