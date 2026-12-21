package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import java.math.BigDecimal

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonSubTypes(
    JsonSubTypes.Type(FaktaReiseArbeidOffentligTransportDto::class, name = "REISE_ARBEID_OFFENTLIG_TRANSPORT"),
    JsonSubTypes.Type(FaktaReiseArbeidPrivatBilDto::class, name = "REISE_ARBEID_PRIVAT_BIL"),
    JsonSubTypes.Type(FaktaReiseArbeidTaxiDto::class, name = "REISE_ARBEID_TAXI"),
    JsonSubTypes.Type(FaktaReiseArbeidUbestemtDto::class, name = "REISE_ARBEID_UBESTEMT"),
    failOnRepeatedNames = true,
)
sealed interface ReiseArbeidVilkårFaktaDto {
    val adresse: String
}

data class FaktaReiseArbeidOffentligTransportDto(
    override val adresse: String,
    val utgifterOffentligTransport: BigDecimal,
    val nødvendigUtgift: NødvendigUtgiftDto,
) : ReiseArbeidVilkårFaktaDto

data class FaktaReiseArbeidPrivatBilDto(
    override val adresse: String,
    val totalReiseavstand: BigDecimal,
    val nødvendigUtgift: NødvendigUtgiftDto,
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
) : ReiseArbeidVilkårFaktaDto

data class FaktaReiseArbeidTaxiDto(
    override val adresse: String,
    val utgifterTaxi: BigDecimal,
    val begrunnelse: String,
    val nødvendigUtgift: NødvendigUtgiftDto,
) : ReiseArbeidVilkårFaktaDto

data class FaktaReiseArbeidUbestemtDto(
    override val adresse: String,
) : ReiseArbeidVilkårFaktaDto
