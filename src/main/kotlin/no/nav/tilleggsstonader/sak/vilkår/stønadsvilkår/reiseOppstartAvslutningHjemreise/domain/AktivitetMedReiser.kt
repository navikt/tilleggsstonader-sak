package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeAktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import java.time.LocalDate

/**
 * Grupperer stønadsvilkår for reise oppstart/avslutning/hjemreise per aktivitet fra inngangsvilkår, med reisene inne i paraplyvilkårene.
 * Inneholder alle aktiviteter for behandlingen, uavhengig av om det finnes reiser knyttet til dem ennå.
 */
data class AktivitetMedReiser(
    val aktivitetId: VilkårperiodeGlobalId,
    val aktivitetType: AktivitetType,
    val tiltaksvariant: TypeAktivitet?,
    val fom: LocalDate,
    val tom: LocalDate,
    val paraplyvilkår: List<VilkårMidlertidigBosted>,
)

data class AktivitetOgParaplyvilkår(
    val aktivitet: VilkårperiodeAktivitet,
    val paraplyvilkår: List<VilkårMidlertidigBosted>,
)