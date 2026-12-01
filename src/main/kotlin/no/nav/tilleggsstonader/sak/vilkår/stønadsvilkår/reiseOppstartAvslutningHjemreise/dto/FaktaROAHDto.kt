package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaReiseROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import java.math.BigDecimal

enum class TypeFaktaROAH {
    OFFENTLIG_TRANSPORT,
    PRIVAT_BIL,
    MIDLERTIDIG_BOSTED,
    UBESTEMT,
}

@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.EXISTING_PROPERTY,
    property = "type",
    visible = true,
)
@JsonSubTypes(
    JsonSubTypes.Type(FaktaROAHOffentligTransportDto::class, name = "OFFENTLIG_TRANSPORT"),
    JsonSubTypes.Type(FaktaROAHPrivatBilDto::class, name = "PRIVAT_BIL"),
    JsonSubTypes.Type(FaktaROAHUbestemtDto::class, name = "UBESTEMT"),
    JsonSubTypes.Type(FaktaMidlertidigBostedDto::class, name = "MIDLERTIDIG_BOSTED"),
)
sealed interface FaktaROAHDto {
    val type: TypeFaktaROAH
}

sealed interface FaktaROAHReiseDto : FaktaROAHDto {
    val typeReiseformål: TypeReiseformål

    fun mapTilFakta(): FaktaReiseROAH
}

data class FaktaROAHOffentligTransportDto(
    override val typeReiseformål: TypeReiseformål,
    val nødvendigUtgift: NødvendigUtgiftDto,
    val utgifterOffentligTransport: BigDecimal,
    val begrunnelse: String? = null,
) : FaktaROAHReiseDto {
    override val type = TypeFaktaROAH.OFFENTLIG_TRANSPORT

    override fun mapTilFakta() =
        FaktaOffentligTransport(
            typeReiseformål = typeReiseformål,
            nødvendigUtgift = nødvendigUtgift.tilDomene(),
            utgifterOffentligTransport = utgifterOffentligTransport,
            begrunnelse = begrunnelse,
        )
}

data class FaktaROAHPrivatBilDto(
    override val typeReiseformål: TypeReiseformål,
    val nødvendigUtgift: NødvendigUtgiftDto,
    val reiseavstand: BigDecimal,
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
    val begrunnelse: String? = null,
) : FaktaROAHReiseDto {
    override val type = TypeFaktaROAH.PRIVAT_BIL

    override fun mapTilFakta() =
        FaktaPrivatBil(
            typeReiseformål = typeReiseformål,
            nødvendigUtgift = nødvendigUtgift.tilDomene(),
            reiseavstand = reiseavstand,
            bompenger = bompenger,
            fergekostnad = fergekostnad,
            parkering = parkering,
            piggdekkavgift = piggdekkavgift,
            begrunnelse = begrunnelse,
        )
}

data class FaktaROAHUbestemtDto(
    override val typeReiseformål: TypeReiseformål,
) : FaktaROAHReiseDto {
    override val type = TypeFaktaROAH.UBESTEMT

    override fun mapTilFakta() = FaktaUbestemtType(typeReiseformål = typeReiseformål)
}

data class FaktaMidlertidigBostedDto(
    val fraAdresse: String,
    val tilAdresse: String,
    val antallHjemreiserOrdinærKvote: Int? = null,
    val begrunnelseAntallHjemreiser: String? = null,
) : FaktaROAHDto {
    override val type = TypeFaktaROAH.MIDLERTIDIG_BOSTED

    fun mapTilFakta() =
        FaktaMidlertidigBosted(
            fraAdresse = fraAdresse,
            tilAdresse = tilAdresse,
            antallHjemreiserOrdinærKvote = antallHjemreiserOrdinærKvote,
            begrunnelseAntallHjemreiser = begrunnelseAntallHjemreiser,
        )
}
