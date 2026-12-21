package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain

import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import java.math.BigDecimal

sealed interface ReiseArbeidVilkårFakta : VilkårFakta {
    val adresse: String

    fun faktatype(): TypeVilkårFakta =
        when (this) {
            is FaktaReiseArbeidOffentligTransport -> TypeVilkårFakta.REISE_ARBEID_OFFENTLIG_TRANSPORT
            is FaktaReiseArbeidPrivatBil -> TypeVilkårFakta.REISE_ARBEID_PRIVAT_BIL
            is FaktaReiseArbeidTaxi -> TypeVilkårFakta.REISE_ARBEID_TAXI
            is FaktaReiseArbeidUbestemt -> TypeVilkårFakta.REISE_ARBEID_UBESTEMT
        }

    fun valider() {
        brukerfeilHvis(adresse.isBlank()) { "Skriv inn adressen brukeren skal reise til" }
        when (this) {
            is FaktaReiseArbeidOffentligTransport -> {
                brukerfeilHvis(utgifterOffentligTransport <= BigDecimal.ZERO) { "Utgiften til offentlig transport må være større enn 0" }
            }

            is FaktaReiseArbeidPrivatBil -> {
                brukerfeilHvis(totalReiseavstand <= BigDecimal.ZERO) { "Samlet kjøreavstand tur/retur må være større enn 0" }
                brukerfeilHvis(listOfNotNull(bompenger, fergekostnad, parkering, piggdekkavgift).any { it < BigDecimal.ZERO }) {
                    "Ekstrautgifter kan ikke være negative"
                }
            }

            is FaktaReiseArbeidTaxi -> {
                brukerfeilHvis(utgifterTaxi <= BigDecimal.ZERO) { "Utgiften til taxi må være større enn 0" }
                brukerfeilHvis(begrunnelse.isBlank()) { "Du må spesifisere utgiften til taxi" }
            }

            is FaktaReiseArbeidUbestemt -> Unit
        }
    }
}

data class FaktaReiseArbeidOffentligTransport(
    override val adresse: String,
    val utgifterOffentligTransport: BigDecimal,
    val nødvendigUtgift: NødvendigUtgift,
) : ReiseArbeidVilkårFakta

data class FaktaReiseArbeidPrivatBil(
    override val adresse: String,
    val totalReiseavstand: BigDecimal,
    val nødvendigUtgift: NødvendigUtgift,
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
) : ReiseArbeidVilkårFakta

data class FaktaReiseArbeidTaxi(
    override val adresse: String,
    val utgifterTaxi: BigDecimal,
    val begrunnelse: String,
    val nødvendigUtgift: NødvendigUtgift,
) : ReiseArbeidVilkårFakta

data class FaktaReiseArbeidUbestemt(
    override val adresse: String,
) : ReiseArbeidVilkårFakta
