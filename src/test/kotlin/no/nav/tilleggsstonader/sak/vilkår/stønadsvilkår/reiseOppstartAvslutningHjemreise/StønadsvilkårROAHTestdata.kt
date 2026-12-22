package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.util.dummyAktivitetId
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SvarOgBegrunnelseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.nødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.ROAHTestUtil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import java.math.BigDecimal
import java.time.LocalDate

fun lagreVilkårMidlertidigBostedDtoROAH(
    fom: LocalDate = 1 januar 2025,
    tom: LocalDate = 31 januar 2025,
    aktivitetId: VilkårperiodeGlobalId = dummyAktivitetId,
    svar: Map<RegelId, SvarOgBegrunnelseDto>? = null,
    antallHjemreiser: Int = 4,
) = LagreVilkårMidlertidigBostedDto(
    fom = fom,
    tom = tom,
    aktivitetId = aktivitetId,
    svar = svar ?: ROAHTestUtil.oppfylteSvarMidlertidigBostedDto(),
    fakta = faktaMidlertidigBostedDto(antallHjemreiser),
)

fun faktaMidlertidigBostedDto(antallHjemreiser: Int = 4) =
    FaktaMidlertidigBostedDto(
        fraAdresse = "Adresse 1",
        tilAdresse = "Adresse 2",
        antallHjemreiserOrdinærKvote = antallHjemreiser,
        begrunnelseAntallHjemreiser = "Begrunnelse",
    )

fun lagreVilkårReiseDtoROAH(
    fom: LocalDate = 1 januar 2025,
    tom: LocalDate? = null,
    reiseId: ReiseId = dummyReiseId,
    parentVilkår: VilkårGlobalId,
    typeReiseformål: TypeReiseformål = TypeReiseformål.OPPSTART,
    svar: Map<RegelId, SvarOgBegrunnelseDto>? = null,
    fakta: FaktaROAHReiseDto = faktaROAHOffentligTransportDto(typeReiseformål = typeReiseformål),
) = LagreVilkårROAHReiseDto(
    fom = fom,
    tom = tom,
    reiseId = reiseId,
    svar =
        svar ?: when (typeReiseformål) {
            TypeReiseformål.HJEMREISE -> ROAHTestUtil.oppfylteSvarHjemreiseOffentligTransportDto()
            TypeReiseformål.OPPSTART, TypeReiseformål.AVSLUTNING ->
                ROAHTestUtil.oppfylteSvarOppstartAvslutningOffentligTransportDto()
        },
    fakta = fakta,
    parentVilkår = parentVilkår,
)

fun faktaROAHOffentligTransportDto(
    typeReiseformål: TypeReiseformål = TypeReiseformål.OPPSTART,
    utgifterOffentligTransport: BigDecimal = 40.toBigDecimal(),
    nødvendigUtgift: NødvendigUtgiftDto = nødvendigUtgiftDto(),
) = FaktaROAHOffentligTransportDto(
    typeReiseformål = typeReiseformål,
    nødvendigUtgift = nødvendigUtgift,
    utgifterOffentligTransport = utgifterOffentligTransport,
)
