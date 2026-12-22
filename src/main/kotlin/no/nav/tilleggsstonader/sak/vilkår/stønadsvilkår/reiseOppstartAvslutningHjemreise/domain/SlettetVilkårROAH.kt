package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.sak.felles.domain.VilkårId

data class SlettetVilkårROAH(
    val slettetPermanent: Boolean,
    val vilkårId: VilkårId,
    val paraplyvilkår: VilkårMidlertidigBosted?,
)
