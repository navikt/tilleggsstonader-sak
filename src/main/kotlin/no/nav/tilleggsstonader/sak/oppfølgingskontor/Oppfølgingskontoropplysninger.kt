package no.nav.tilleggsstonader.sak.oppfølgingskontor

class Oppfølgingskontoropplysninger(
    val nåværendeTilhørighet: Oppfolgingsenhet?,
    // null betyr at historikken ikke er tilgjengelig, ikke at oppslaget ga en tom liste.
    val historikk: List<Kontorhistorikkinnslag>?,
) {
    private fun nyesteAktuelleKontor(): Kontorhistorikkinnslag? =
        nyesteAvType("ARBEIDSOPPFOLGING")
            ?: nyesteAvType("ARENA")
            ?: nyesteAvType("GEOGRAFISK_TILKNYTNING")

    private fun nyesteAvType(kontorType: String): Kontorhistorikkinnslag? =
        historikk
            ?.asSequence()
            ?.filter { it.kontorType == kontorType }
            ?.maxByOrNull { it.endretTidspunkt.toInstant() }

    internal fun kildeVedAvvik(): String? {
        val nyeste = nyesteAktuelleKontor()
        return when {
            nåværendeTilhørighet?.id == nyeste?.kontorId -> null
            nyeste != null -> "historikk"
            else -> "tilhørighet"
        }
    }

    fun hentKontorForUtbetaling(): Oppfolgingsenhet =
        nyesteAktuelleKontor()
            ?.takeIf { it.kontorId != nåværendeTilhørighet?.id }
            ?.let { Oppfolgingsenhet(it.kontorId, it.kontorNavn ?: it.kontorId, it.kontorType) }
            ?: nåværendeTilhørighet
            ?: error("Finner ikke oppfølgingsenhet for person")
}
