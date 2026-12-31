package no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain

data class BeregningsresultatDagligReise(
    val offentligTransport: BeregningsresultatOffentligTransport?,
    val privatBil: BeregningsresultatPrivatBil?,
    // Default for å kunne lese vedtak lagret før piggdekkavgift ble beregnet
    val piggdekk: BeregningsresultatPiggdekk? = null,
)
