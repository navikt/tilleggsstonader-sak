package no.nav.tilleggsstonader.sak.opplysninger.fullmakt

import no.nav.tilleggsstonader.kontrakter.felles.Tema.Companion.gjelderTemaTilleggsstønader
import no.nav.tilleggsstonader.sak.opplysninger.fullmakt.domain.Fullmektig
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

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
                        temaer = it.temaer,
                    )
                }.filter { it.temaer.any(::gjelderTemaTilleggsstønader) }
        } catch (ex: Exception) {
            log.error("Kunne ikke hente fullmakter: {}", ex.message)
            emptyList()
        }
}
