package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Periode
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import java.math.BigDecimal
import java.time.LocalDate

@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type",
)
@JsonSubTypes(
    JsonSubTypes.Type(FaktaLøpendeUtgifterEnBolig::class, name = "LØPENDE_UTGIFTER_EN_BOLIG"),
    JsonSubTypes.Type(FaktaDagligReiseOffentligTransport::class, name = "DAGLIG_REISE_OFFENTLIG_TRANSPORT"),
    JsonSubTypes.Type(FaktaDagligReisePrivatBil::class, name = "DAGLIG_REISE_PRIVAT_BIL"),
    JsonSubTypes.Type(FaktaDagligReiseUbestemt::class, name = "DAGLIG_REISE_UBESTEMT"),
    JsonSubTypes.Type(FaktaDagligReisePiggdekk::class, name = "DAGLIG_REISE_PIGGDEKK"),
    JsonSubTypes.Type(FaktaReiseTilSamlingOffentligTransport::class, name = "REISE_TIL_SAMLING_OFFENTLIG_TRANSPORT"),
    JsonSubTypes.Type(FaktaReiseTilSamlingPrivatBil::class, name = "REISE_TIL_SAMLING_PRIVAT_BIL"),
    JsonSubTypes.Type(FaktaReiseTilSamlingDrosje::class, name = "REISE_TIL_SAMLING_DROSJE"),
    JsonSubTypes.Type(FaktaReiseTilSamlingUbestemt::class, name = "REISE_TIL_SAMLING_UBESTEMT"),
    JsonSubTypes.Type(
        FaktaROAHOffentligTransport::class,
        name = "REISE_OPPSTART_AVSLUTNING_HJEMREISE_OFFENTLIG_TRANSPORT",
    ),
    JsonSubTypes.Type(
        FaktaROAHPrivatBil::class,
        name = "REISE_OPPSTART_AVSLUTNING_HJEMREISE_PRIVAT_BIL",
    ),
    JsonSubTypes.Type(
        FaktaROAHUbestemt::class,
        name = "REISE_OPPSTART_AVSLUTNING_HJEMREISE_UBESTEMT",
    ),
    JsonSubTypes.Type(
        FaktaROAHMidlertidigBosted::class,
        name = "REISE_OPPSTART_AVSLUTNING_HJEMREISE_MIDLERTIDIG_BOSTED",
    ),
    JsonSubTypes.Type(FaktaFlyttebyrå::class, name = "FLYTTING_FLYTTEBYRÅ"),
    JsonSubTypes.Type(FaktaFlytteSelv::class, name = "FLYTTING_FLYTTE_SELV"),
    JsonSubTypes.Type(FaktaFlyttingUbestemt::class, name = "FLYTTING_UBESTEMT"),
    JsonSubTypes.Type(FaktaReiseArbeidOffentligTransport::class, name = "REISE_ARBEID_OFFENTLIG_TRANSPORT"),
    JsonSubTypes.Type(FaktaReiseArbeidPrivatBil::class, name = "REISE_ARBEID_PRIVAT_BIL"),
    JsonSubTypes.Type(FaktaReiseArbeidTaxi::class, name = "REISE_ARBEID_TAXI"),
    JsonSubTypes.Type(FaktaReiseArbeidUbestemt::class, name = "REISE_ARBEID_UBESTEMT"),
    failOnRepeatedNames = true,
)
sealed interface VilkårFakta

data class FaktaLøpendeUtgifterEnBolig(
    val utgiftHjemsted: Int,
    val utgiftAktivitetssted: Int,
) : VilkårFakta

/**
 * Fakta som refererer til en aktivitet. Aktiviteten kan ikke slettes eller settes til ikke oppfylt
 * så lenge et ikke-slettet vilkår refererer til den.
 */
sealed interface KnyttetTilAktivitet {
    val aktivitetId: VilkårperiodeGlobalId
}

sealed interface ReiseVilkårFakta : VilkårFakta {
    val reiseId: ReiseId
    val adresse: String?
}

sealed interface FlyttingVilkårFakta : VilkårFakta {
    val adresse: String
}

data class FaktaFlyttebyrå(
    val tilbud: List<FlyttebyråTilbud>,
    val dokumenterteUtgifter: DokumenterteUtgifter,
    val nødvendigUtgift: NødvendigUtgift,
    override val adresse: String,
) : FlyttingVilkårFakta

data class FlyttebyråTilbud(
    val navn: String?,
    val pris: Int?,
)

data class FaktaFlytteSelv(
    val avstandEnVei: Int?,
    val henger: BigDecimal?,
    val leiebil: BigDecimal?,
    val bompenger: BigDecimal?,
    val ferge: BigDecimal?,
    val parkering: BigDecimal?,
    val annet: BigDecimal?,
    val nødvendigUtgift: NødvendigUtgift,
    override val adresse: String,
    val dokumenterteUtgifter: DokumenterteUtgifter,
) : FlyttingVilkårFakta

data class FaktaFlyttingUbestemt(
    override val adresse: String,
) : FlyttingVilkårFakta

data class FaktaReiseTilSamlingOffentligTransport(
    override val reiseId: ReiseId,
    override val adresse: String?,
    val nødvendigUtgift: NødvendigUtgift,
    val utgifterOffentligTransport: BigDecimal,
    val begrunnelse: String,
    val aktivitetId: VilkårperiodeGlobalId? = null,
) : ReiseVilkårFakta

data class FaktaReiseTilSamlingPrivatBil(
    override val reiseId: ReiseId,
    override val adresse: String?,
    val nødvendigUtgift: NødvendigUtgift,
    val reiseavstand: BigDecimal,
    val begrunnelse: String?,
    val aktivitetId: VilkårperiodeGlobalId? = null,
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
) : ReiseVilkårFakta

data class FaktaReiseTilSamlingDrosje(
    override val reiseId: ReiseId,
    override val adresse: String?,
    val nødvendigUtgift: NødvendigUtgift,
    val utgifterDrosje: BigDecimal,
    val begrunnelse: String,
    val aktivitetId: VilkårperiodeGlobalId? = null,
) : ReiseVilkårFakta

data class FaktaReiseTilSamlingUbestemt(
    override val reiseId: ReiseId,
    override val adresse: String?,
) : ReiseVilkårFakta

sealed interface ROAHVilkårFakta :
    VilkårFakta,
    KnyttetTilAktivitet {
    override val aktivitetId: VilkårperiodeGlobalId
}

sealed interface ROAHReiseVilkårFakta : ROAHVilkårFakta {
    val reiseId: ReiseId
    val typeReiseformål: TypeReiseformål
}

data class FaktaROAHOffentligTransport(
    override val reiseId: ReiseId,
    override val aktivitetId: VilkårperiodeGlobalId,
    override val typeReiseformål: TypeReiseformål,
    val nødvendigUtgift: NødvendigUtgift,
    val utgifterOffentligTransport: BigDecimal,
    val begrunnelse: String?,
) : ROAHReiseVilkårFakta

data class FaktaROAHPrivatBil(
    override val reiseId: ReiseId,
    override val aktivitetId: VilkårperiodeGlobalId,
    override val typeReiseformål: TypeReiseformål,
    val nødvendigUtgift: NødvendigUtgift,
    val reiseavstand: BigDecimal,
    val bompenger: BigDecimal? = null,
    val fergekostnad: BigDecimal? = null,
    val parkering: BigDecimal? = null,
    val piggdekkavgift: BigDecimal? = null,
    val begrunnelse: String?,
) : ROAHReiseVilkårFakta

data class FaktaROAHUbestemt(
    override val reiseId: ReiseId,
    override val aktivitetId: VilkårperiodeGlobalId,
    override val typeReiseformål: TypeReiseformål,
) : ROAHReiseVilkårFakta

data class FaktaROAHMidlertidigBosted(
    override val aktivitetId: VilkårperiodeGlobalId,
    val fraAdresse: String,
    val tilAdresse: String,
    val antallHjemreiserOrdinærKvote: Int? = null,
    val begrunnelseAntallHjemreiser: String? = null,
) : ROAHVilkårFakta

data class FaktaDagligReiseUbestemt(
    override val reiseId: ReiseId,
    override val adresse: String?,
) : ReiseVilkårFakta

data class FaktaDagligReiseOffentligTransport(
    override val reiseId: ReiseId,
    val reisedagerPerUke: Int,
    val prisEnkelbillett: Int?,
    val prisSyvdagersbillett: Int?,
    val prisTrettidagersbillett: Int?,
    override val adresse: String?,
    val tiltaksvariant: TypeAktivitet? = null,
) : ReiseVilkårFakta

data class FaktaDagligReisePrivatBil(
    override val reiseId: ReiseId,
    val totalReiseavstand: BigDecimal,
    val faktaDelperioder: List<FaktaDelperiodePrivatBil>,
    override val adresse: String?,
    override val aktivitetId: VilkårperiodeGlobalId,
) : ReiseVilkårFakta,
    KnyttetTilAktivitet

data class FaktaDagligReisePiggdekk(
    override val aktivitetId: VilkårperiodeGlobalId,
    val vurderingBilligsteOblat: String,
    val typeOblat: TypeOblat,
    val beløp: BigDecimal,
) : VilkårFakta,
    KnyttetTilAktivitet

data class FaktaDelperiodePrivatBil(
    override val fom: LocalDate,
    override val tom: LocalDate,
    val reisedagerPerUke: Int,
    val bompengerPerDag: BigDecimal?,
    val fergekostnadPerDag: BigDecimal?,
    val skalBehandlesManuelt: Boolean,
    val begrunnelseManuellBehandling: String?,
) : Periode<LocalDate> {
    init {
        brukerfeilHvis(reisedagerPerUke <= 0) {
            "Reisedager per uke må være større enn 0"
        }
        brukerfeilHvis(reisedagerPerUke > 7) {
            "Reisedager per uke kan ikke være mer enn 7"
        }
        brukerfeilHvis(bompengerPerDag != null && bompengerPerDag < BigDecimal.ZERO) {
            "Bompengeprisen må være større enn 0"
        }
        brukerfeilHvis(fergekostnadPerDag != null && fergekostnadPerDag < BigDecimal.ZERO) {
            "Fergekostnaden må være større enn 0"
        }
    }
}

enum class TypeVilkårFakta {
    LØPENDE_UTGIFTER_EN_BOLIG,
    FLYTTING_FLYTTEBYRÅ,
    FLYTTING_FLYTTE_SELV,
    FLYTTING_UBESTEMT,
    DAGLIG_REISE_OFFENTLIG_TRANSPORT,
    DAGLIG_REISE_PRIVAT_BIL,
    DAGLIG_REISE_UBESTEMT,
    DAGLIG_REISE_PIGGDEKK,
    REISE_TIL_SAMLING_OFFENTLIG_TRANSPORT,
    REISE_TIL_SAMLING_PRIVAT_BIL,
    REISE_TIL_SAMLING_DROSJE,
    REISE_TIL_SAMLING_UBESTEMT,
    REISE_OPPSTART_AVSLUTNING_HJEMREISE_OFFENTLIG_TRANSPORT,
    REISE_OPPSTART_AVSLUTNING_HJEMREISE_PRIVAT_BIL,
    REISE_OPPSTART_AVSLUTNING_HJEMREISE_UBESTEMT,
    REISE_OPPSTART_AVSLUTNING_HJEMREISE_MIDLERTIDIG_BOSTED,
    REISE_ARBEID_OFFENTLIG_TRANSPORT,
    REISE_ARBEID_PRIVAT_BIL,
    REISE_ARBEID_TAXI,
    REISE_ARBEID_UBESTEMT,
}

enum class TypeOblat {
    SESONGOBLAT,
    MÅNEDSOBLAT,
    DAGSOBLAT,
}
