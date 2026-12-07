package no.nav.tilleggsstonader.sak.opplysninger.fullmakt.dto

import java.time.LocalDate

data class FullmektigDto(
    val fullmektigIdent: String,
    val fullmektigNavn: String,
    val gyldigFraOgMed: LocalDate,
    val gyldigTilOgMed: LocalDate?,
    val temaer: List<String>,
)
