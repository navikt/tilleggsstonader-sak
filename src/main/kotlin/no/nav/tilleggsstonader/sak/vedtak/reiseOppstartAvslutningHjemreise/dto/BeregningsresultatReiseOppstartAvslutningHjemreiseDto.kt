package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatReiseROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.PeriodeMidlertidigBosted
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.Transportmiddel
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.VedtaksperiodeGrunnlag
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårROAH
import java.math.BigDecimal
import java.time.LocalDate

data class BeregningsresultatReiseOppstartAvslutningHjemreiseDto(
    val beregningsplan: Beregningsplan,
    val perioder: List<PerioderMidlertidigBostedDto>,
)

data class PerioderMidlertidigBostedDto(
    val adresseOriginaltBosted: String,
    val adresseMidlertidigBosted: String,
    val fom: LocalDate,
    val tom: LocalDate,
    val reiser: List<BeregningsresultatReiseROAHDto>,
)

data class BeregningsresultatReiseROAHDto(
    val reiseId: ReiseId,
    val grunnlag: BeregningsgrunnlagROAHDto,
    val beløp: BigDecimal,
)

@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.EXISTING_PROPERTY,
    property = "transportmiddel",
)
@JsonSubTypes(
    JsonSubTypes.Type(BeregningsgrunnlagOffentligTransportDto::class, name = "OFFENTLIG_TRANSPORT"),
    JsonSubTypes.Type(BeregningsgrunnlagPrivatBilDto::class, name = "PRIVAT_BIL"),
)
sealed interface BeregningsgrunnlagROAHDto {
    val fom: LocalDate
    val tom: LocalDate
    val typeReiseformål: TypeReiseformål
    val transportmiddel: Transportmiddel
    val vedtaksperioder: List<VedtaksperiodeGrunnlag>
}

data class BeregningsgrunnlagOffentligTransportDto(
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val typeReiseformål: TypeReiseformål,
    override val vedtaksperioder: List<VedtaksperiodeGrunnlag>,
    val utgifter: BigDecimal,
) : BeregningsgrunnlagROAHDto {
    override val transportmiddel = Transportmiddel.OFFENTLIG_TRANSPORT
}

data class BeregningsgrunnlagPrivatBilDto(
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val typeReiseformål: TypeReiseformål,
    override val vedtaksperioder: List<VedtaksperiodeGrunnlag>,
    val sats: BigDecimal,
    val totalReiseavstand: BigDecimal,
    val ekstrakostnader: EkstrakostnaderDto,
) : BeregningsgrunnlagROAHDto {
    override val transportmiddel = Transportmiddel.PRIVAT_BIL
}

data class EkstrakostnaderDto(
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
)

fun BeregningsresultatROAH.tilDto(
    beregningsplan: Beregningsplan,
    vilkår: List<VilkårROAH>,
) = BeregningsresultatReiseOppstartAvslutningHjemreiseDto(
    perioder = this.perioder.map { it.tilDto(vilkår) },
    beregningsplan = beregningsplan,
)

private fun PeriodeMidlertidigBosted.tilDto(vilkår: List<VilkårROAH>): PerioderMidlertidigBostedDto {
    val relevantVilkår =
        vilkår.filterIsInstance<VilkårMidlertidigBosted>().singleOrNull { it.globalId == this.globalId }
            ?: feil("Fant ikke entydig bostedsvilkår for beregnet periode")
    return PerioderMidlertidigBostedDto(
        adresseOriginaltBosted = relevantVilkår.fakta.fraAdresse,
        adresseMidlertidigBosted = relevantVilkår.fakta.tilAdresse,
        fom = relevantVilkår.fom,
        tom = relevantVilkår.tom,
        reiser = this.reiser.map { it.tilDto() },
    )
}

private fun BeregningsresultatReiseROAH.tilDto() =
    BeregningsresultatReiseROAHDto(
        reiseId = reiseId,
        grunnlag = grunnlag.tilDto(),
        beløp = beløp,
    )

private fun BeregningsgrunnlagROAH.tilDto(): BeregningsgrunnlagROAHDto =
    when (this) {
        is BeregningsgrunnlagOffentligTransport ->
            BeregningsgrunnlagOffentligTransportDto(
                fom = this.fom,
                tom = this.tom,
                typeReiseformål = this.typeReiseformål,
                vedtaksperioder = this.vedtaksperioder,
                utgifter = this.utgifter,
            )

        is BeregningsgrunnlagPrivatBil ->
            BeregningsgrunnlagPrivatBilDto(
                fom = this.fom,
                tom = this.tom,
                typeReiseformål = this.typeReiseformål,
                vedtaksperioder = this.vedtaksperioder,
                sats = this.sats,
                totalReiseavstand = this.totalReiseavstand,
                ekstrakostnader =
                    EkstrakostnaderDto(
                        bompenger = this.ekstrakostnader.bompenger,
                        fergekostnad = this.ekstrakostnader.fergekostnad,
                        parkering = this.ekstrakostnader.parkering,
                        piggdekkavgift = this.ekstrakostnader.piggdekkavgift,
                    ),
            )
    }
