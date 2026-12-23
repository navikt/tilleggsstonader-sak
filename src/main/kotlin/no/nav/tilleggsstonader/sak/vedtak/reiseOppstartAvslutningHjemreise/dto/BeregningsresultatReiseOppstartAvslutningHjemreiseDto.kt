package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.dto.VedtaksperiodeDto
import no.nav.tilleggsstonader.sak.vedtak.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagOffentligTransport
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsgrunnlagROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.BeregningsresultatReiseROAH
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.PeriodeMidlertidigBosted
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.Transportmiddel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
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
    val tiltaksvariant: TypeAktivitet?,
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
    val vedtaksperioder: List<VedtaksperiodeDto>
    val begrunnelse: String?
}

data class BeregningsgrunnlagOffentligTransportDto(
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val typeReiseformål: TypeReiseformål,
    override val vedtaksperioder: List<VedtaksperiodeDto>,
    val utgifter: BigDecimal,
    override val begrunnelse: String? = null,
) : BeregningsgrunnlagROAHDto {
    override val transportmiddel = Transportmiddel.OFFENTLIG_TRANSPORT
}

data class BeregningsgrunnlagPrivatBilDto(
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val typeReiseformål: TypeReiseformål,
    override val vedtaksperioder: List<VedtaksperiodeDto>,
    val sats: BigDecimal,
    val totalReiseavstand: BigDecimal,
    val kjøreutgift: BigDecimal,
    val ekstrakostnader: EkstrakostnaderDto,
    override val begrunnelse: String? = null,
) : BeregningsgrunnlagROAHDto {
    override val transportmiddel = Transportmiddel.PRIVAT_BIL
}

data class EkstrakostnaderDto(
    val totalsum: BigDecimal,
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
)

fun BeregningsresultatROAH.tilDto(beregningsplan: Beregningsplan) =
    BeregningsresultatReiseOppstartAvslutningHjemreiseDto(
        perioder = this.perioder.map { it.tilDto() },
        beregningsplan = beregningsplan,
    )

private fun PeriodeMidlertidigBosted.tilDto(): PerioderMidlertidigBostedDto =
    PerioderMidlertidigBostedDto(
        adresseOriginaltBosted = adresseOriginaltBosted,
        adresseMidlertidigBosted = adresseMidlertidigBosted,
        fom = fom,
        tom = tom,
        tiltaksvariant = tiltaksvariant,
        reiser = this.reiser.map { it.tilDto() },
    )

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
                vedtaksperioder = this.vedtaksperioder.tilDto(),
                utgifter = this.utgifter,
                begrunnelse = this.begrunnelse,
            )

        is BeregningsgrunnlagPrivatBil ->
            BeregningsgrunnlagPrivatBilDto(
                fom = this.fom,
                tom = this.tom,
                typeReiseformål = this.typeReiseformål,
                vedtaksperioder = this.vedtaksperioder.tilDto(),
                sats = this.sats,
                totalReiseavstand = this.totalReiseavstand,
                kjøreutgift = this.kjøreutgift,
                begrunnelse = this.begrunnelse,
                ekstrakostnader =
                    EkstrakostnaderDto(
                        totalsum = this.ekstrakostnader.totalsum,
                        bompenger = this.ekstrakostnader.bompenger,
                        fergekostnad = this.ekstrakostnader.fergekostnad,
                        parkering = this.ekstrakostnader.parkering,
                        piggdekkavgift = this.ekstrakostnader.piggdekkavgift,
                    ),
            )
    }
