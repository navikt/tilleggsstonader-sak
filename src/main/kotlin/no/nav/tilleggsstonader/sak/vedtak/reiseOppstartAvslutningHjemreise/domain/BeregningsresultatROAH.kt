package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import java.math.BigDecimal
import java.time.LocalDate

data class BeregningsresultatROAH(
    val perioder: List<PeriodeMidlertidigBosted>,
)

data class PeriodeMidlertidigBosted(
    val globalId: VilkårGlobalId,
    val adresseOriginaltBosted: String,
    val adresseMidlertidigBosted: String,
    val fom: LocalDate,
    val tom: LocalDate,
    val tiltaksvariant: TypeAktivitet?,
    val reiser: List<BeregningsresultatReiseROAH>,
)

data class BeregningsresultatReiseROAH(
    val reiseId: ReiseId,
    val grunnlag: BeregningsgrunnlagROAH,
    val beløp: BigDecimal,
)

@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.EXISTING_PROPERTY,
    property = "transportmiddel",
)
@JsonSubTypes(
    JsonSubTypes.Type(BeregningsgrunnlagOffentligTransport::class, name = "OFFENTLIG_TRANSPORT"),
    JsonSubTypes.Type(BeregningsgrunnlagPrivatBil::class, name = "PRIVAT_BIL"),
)
sealed interface BeregningsgrunnlagROAH {
    val fom: LocalDate
    val tom: LocalDate
    val typeReiseformål: TypeReiseformål
    val transportmiddel: Transportmiddel
    val vedtaksperioder: List<VedtaksperiodeBeregning>
    val begrunnelse: String?
}

data class BeregningsgrunnlagOffentligTransport(
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val typeReiseformål: TypeReiseformål,
    override val vedtaksperioder: List<VedtaksperiodeBeregning>,
    val utgifter: BigDecimal,
    override val begrunnelse: String? = null,
) : BeregningsgrunnlagROAH {
    override val transportmiddel = Transportmiddel.OFFENTLIG_TRANSPORT
}

data class BeregningsgrunnlagPrivatBil(
    override val fom: LocalDate,
    override val tom: LocalDate,
    override val typeReiseformål: TypeReiseformål,
    override val vedtaksperioder: List<VedtaksperiodeBeregning>,
    val sats: BigDecimal,
    val totalReiseavstand: BigDecimal,
    val ekstrakostnader: Ekstrakostnader,
    override val begrunnelse: String? = null,
) : BeregningsgrunnlagROAH {
    override val transportmiddel = Transportmiddel.PRIVAT_BIL

    @get:JsonIgnore
    val kjøreutgift: BigDecimal get() = totalReiseavstand.multiply(sats)
}

data class Ekstrakostnader(
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
) {
    @get:JsonIgnore
    val totalsum: BigDecimal
        get() = listOfNotNull(bompenger, fergekostnad, parkering, piggdekkavgift).fold(BigDecimal.ZERO, BigDecimal::add)
}

enum class Transportmiddel {
    OFFENTLIG_TRANSPORT,
    PRIVAT_BIL,
    DROSJE,
}
