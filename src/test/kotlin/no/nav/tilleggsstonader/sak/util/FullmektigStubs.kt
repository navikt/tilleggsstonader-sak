package no.nav.tilleggsstonader.sak.util

import no.nav.tilleggsstonader.kontrakter.fullmakt.FullmektigDto

object FullmektigStubs {
    val gyldig =
        FullmektigDto(
            fullmektigIdent = "66611144422",
            temaer = listOf("TSO"),
        )
    val ikkeRelevantTema = gyldig.copy(temaer = listOf("AAP"))
    val medFlereTemaer = gyldig.copy(temaer = listOf("AAP", "XXX", "TSR"))
}
