package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

/** Et vilkår som er lagret, med paraplyvilkåret det hører til. [vilkår] er enten [paraply] selv eller en reise i det. */
data class LagretVilkårROAH(
    val paraply: VilkårMidlertidigBosted,
    val vilkår: VilkårROAH,
)

data class SlettetVilkårROAH(
    val slettetPermanent: Boolean,
    val vilkår: LagretVilkårROAH,
)
