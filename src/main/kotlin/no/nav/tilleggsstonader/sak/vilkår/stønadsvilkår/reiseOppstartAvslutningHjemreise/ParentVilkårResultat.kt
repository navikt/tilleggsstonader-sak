package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted

/**
 * Et vilkår med paraply er bare oppfylt når paraplyen er oppfylt. Et slettet vilkår forblir slettet.
 * Samme regel som [VilkårMidlertidigBosted.utledResultat], hold dem like.
 */
fun Vilkår.medResultatFraParent(parent: Vilkår?): Vilkår {
    if (parentVilkår == null || status == VilkårStatus.SLETTET) return this

    return if (parent?.resultat == Vilkårsresultat.OPPFYLT) this else copy(resultat = Vilkårsresultat.IKKE_OPPFYLT)
}

fun List<Vilkår>.medResultatFraParent(): List<Vilkår> {
    val vilkårPerGlobalId = mapNotNull { vilkår -> vilkår.globalId?.let { it to vilkår } }.toMap()

    return map { vilkår -> vilkår.medResultatFraParent(vilkårPerGlobalId[vilkår.parentVilkår]) }
}
