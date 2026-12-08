package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto

import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHDtoMapper.tilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.SlettetVilkårROAH

data class SlettVilkårRequestDto(
    val kommentar: String? = null,
)

data class SlettVilkårResultatDto(
    val slettetPermanent: Boolean,
    val vilkårId: VilkårId,
    val paraplyvilkår: VilkårMidlertidigBostedDto?,
)

fun SlettetVilkårROAH.tilROAHDto() =
    SlettVilkårResultatDto(
        slettetPermanent = this.slettetPermanent,
        vilkårId = this.vilkårId,
        paraplyvilkår = this.paraplyvilkår?.tilDto(),
    )
