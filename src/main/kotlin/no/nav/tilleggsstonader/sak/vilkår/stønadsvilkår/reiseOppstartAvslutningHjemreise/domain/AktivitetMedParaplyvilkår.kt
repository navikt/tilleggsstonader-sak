package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeAktivitet

data class AktivitetMedParaplyvilkår(
    val aktivitet: VilkårperiodeAktivitet,
    val paraplyvilkår: List<VilkårMidlertidigBosted>,
)
