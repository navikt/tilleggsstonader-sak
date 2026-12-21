package no.nav.tilleggsstonader.sak.behandling.oppsummering

import com.fasterxml.jackson.annotation.JsonGetter
import no.nav.tilleggsstonader.kontrakter.felles.KopierPeriode
import no.nav.tilleggsstonader.kontrakter.felles.Periode
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vedtak.læremidler.domain.Studienivå
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReiseOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReisePrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReiseUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaFlytteSelv
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaFlyttebyrå
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaFlyttingUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaLøpendeUtgifterEnBolig
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingDrosje
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ROAHReiseVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseArbeidVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaAktivitetsdagerNullable
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaOgVurderingUtil.takeIfFakta
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaProsent
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaStudienivå
import java.time.LocalDate
import java.util.UUID

data class BehandlingOppsummeringDto(
    val aktiviteter: List<OppsummertVilkårperiode>,
    val målgrupper: List<OppsummertVilkårperiode>,
    val vilkår: List<Stønadsvilkår>,
    val vedtak: OppsummertVedtak?,
) {
    @JsonGetter
    fun finnesDataÅOppsummere(): Boolean =
        aktiviteter.isNotEmpty() ||
            målgrupper.isNotEmpty() ||
            vilkår.isNotEmpty() ||
            vedtak != null
}

data class OppsummertVilkårperiode(
    val id: UUID,
    override val fom: LocalDate,
    override val tom: LocalDate,
    val type: VilkårperiodeType,
    val resultat: ResultatVilkårperiode,
    val aktivitetsdager: Int?,
    val varient: String?,
    val studienivå: Studienivå?,
    val studieprosent: Int?,
) : Periode<LocalDate>,
    KopierPeriode<OppsummertVilkårperiode> {
    override fun medPeriode(
        fom: LocalDate,
        tom: LocalDate,
    ): OppsummertVilkårperiode = this.copy(fom = fom, tom = tom)
}

fun Vilkårperiode.tilOppsummertVilkårperiode(): OppsummertVilkårperiode =
    OppsummertVilkårperiode(
        id = this.id,
        fom = this.fom,
        tom = this.tom,
        type = this.type,
        resultat = this.resultat,
        aktivitetsdager =
            this.faktaOgVurdering.fakta
                .takeIfFakta<FaktaAktivitetsdagerNullable>()
                ?.aktivitetsdager,
        studienivå =
            this.faktaOgVurdering.fakta
                .takeIfFakta<FaktaStudienivå>()
                ?.studienivå,
        varient = this.tiltaksvariant?.beskrivelse,
        studieprosent =
            this.faktaOgVurdering.fakta
                .takeIfFakta<FaktaProsent>()
                ?.prosent,
    )

data class Stønadsvilkår(
    val type: VilkårType,
    val barnId: BarnId?,
    val vilkår: List<OppsummertVilkår>,
)

data class OppsummertVilkår(
    val id: VilkårId,
    val fom: LocalDate?,
    val tom: LocalDate?,
    val resultat: Vilkårsresultat,
    val utgift: Int?,
    val typeFakta: TypeVilkårFakta?,
    val typeReiseformål: TypeReiseformål?,
    val undervilkår: List<OppsummertVilkår>,
)

fun Vilkår.tilOppsummertVilkår(undervilkår: List<Vilkår> = emptyList()): OppsummertVilkår =
    OppsummertVilkår(
        id = this.id,
        fom = this.fom,
        tom = this.tom,
        resultat = this.resultat,
        utgift = this.utgift,
        typeReiseformål = (this.fakta as? ROAHReiseVilkårFakta)?.typeReiseformål,
        undervilkår = undervilkår.sortedBy { it.fom }.map { it.tilOppsummertVilkår() },
        typeFakta =
            when (this.fakta) {
                is FaktaLøpendeUtgifterEnBolig -> TypeVilkårFakta.LØPENDE_UTGIFTER_EN_BOLIG
                is FaktaFlyttebyrå -> TypeVilkårFakta.FLYTTING_FLYTTEBYRÅ
                is FaktaFlytteSelv -> TypeVilkårFakta.FLYTTING_FLYTTE_SELV
                is FaktaFlyttingUbestemt -> TypeVilkårFakta.FLYTTING_UBESTEMT
                is FaktaDagligReiseOffentligTransport -> TypeVilkårFakta.DAGLIG_REISE_OFFENTLIG_TRANSPORT
                is FaktaDagligReisePrivatBil -> TypeVilkårFakta.DAGLIG_REISE_PRIVAT_BIL
                is FaktaDagligReiseUbestemt -> TypeVilkårFakta.DAGLIG_REISE_UBESTEMT
                is FaktaDagligReisePiggdekk -> TypeVilkårFakta.DAGLIG_REISE_PIGGDEKK
                is FaktaReiseTilSamlingOffentligTransport -> TypeVilkårFakta.REISE_TIL_SAMLING_OFFENTLIG_TRANSPORT
                is FaktaReiseTilSamlingPrivatBil -> TypeVilkårFakta.REISE_TIL_SAMLING_PRIVAT_BIL
                is FaktaReiseTilSamlingDrosje -> TypeVilkårFakta.REISE_TIL_SAMLING_DROSJE
                is FaktaReiseTilSamlingUbestemt -> TypeVilkårFakta.REISE_TIL_SAMLING_UBESTEMT
                is FaktaROAHOffentligTransport ->
                    TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_OFFENTLIG_TRANSPORT
                is FaktaROAHPrivatBil ->
                    TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_PRIVAT_BIL
                is FaktaROAHUbestemt ->
                    TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_UBESTEMT
                is FaktaROAHMidlertidigBosted ->
                    TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_MIDLERTIDIG_BOSTED
                is ReiseArbeidVilkårFakta -> this.fakta.faktatype()
                null -> null
            },
    )
