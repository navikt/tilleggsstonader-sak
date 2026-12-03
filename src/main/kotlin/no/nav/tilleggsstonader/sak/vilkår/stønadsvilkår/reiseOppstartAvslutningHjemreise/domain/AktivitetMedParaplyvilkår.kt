package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeAktivitet

/**
 * En aktivitet fra inngangsvilkårene med paraplyvilkårene for reise oppstart, avslutning og hjemreise som hører til den.
 * Reisene ligger i paraplyvilkårene. Alle aktiviteter i behandlingen tas med, også de uten paraplyvilkår.
 */
data class AktivitetMedParaplyvilkår(
    val aktivitet: VilkårperiodeAktivitet,
    val paraplyvilkår: List<VilkårMidlertidigBosted>,
)
