package no.nav.tilleggsstonader.sak.opplysninger.fullmakt

import no.nav.tilleggsstonader.kontrakter.felles.Tema.Companion.gjelderTemaTilleggsstønader
import no.nav.tilleggsstonader.sak.opplysninger.fullmakt.domain.Fullmektig
import no.nav.tilleggsstonader.sak.util.isEqualOrBefore
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.LocalDate.now

@Component
class FullmaktService(
    private val fullmaktClient: FullmaktClient,
) {
    val log: Logger = LoggerFactory.getLogger(javaClass)

    fun hentFullmektige(fullmaktsgiversIdent: String): List<Fullmektig> =
        try {
            fullmaktClient
                .hentFullmektige(fullmaktsgiversIdent = fullmaktsgiversIdent)
                .map {
                    Fullmektig(
                        ident = it.fullmektigIdent,
                        gyldigFraOgMed = it.gyldigFraOgMed,
                        gyldigTilOgMed = it.gyldigTilOgMed,
                        temaer = it.temaer,
                    )
                }.filter { it.temaer.any(::gjelderTemaTilleggsstønader) }
                .filter { it.erAktiv() }
        } catch (ex: Exception) {
            log.error("Kunne ikke hente fullmakter: {}", ex.message)
            emptyList()
        }
}

private fun Fullmektig.erAktiv() =
    gyldigFraOgMed.isEqualOrBefore(now()) &&
        (gyldigTilOgMed?.isAfter(now()) != false)
