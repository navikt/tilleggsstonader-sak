package no.nav.tilleggsstonader.sak.opplysninger.fullmakt.dto

data class FullmektigDto(
    val fullmektigIdent: String,
    val fullmektigNavn: String,
    val temaer: List<String>,
)
