package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.domain

import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Delvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseArbeidVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.SvarOgBegrunnelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import java.time.LocalDate

data class ReiseArbeidVilkår(
    val id: VilkårId,
    val reisedato: LocalDate,
    val resultat: Vilkårsresultat,
    val status: VilkårStatus,
    val delvilkårsett: List<Delvilkår>,
    val fakta: ReiseArbeidVilkårFakta,
    val kanSlettesPermanent: Boolean,
    val slettetKommentar: String? = null,
)

data class ReiseArbeidVurdering(
    val reisedato: LocalDate,
    val svar: Map<RegelId, SvarOgBegrunnelse>,
    val fakta: ReiseArbeidVilkårFakta,
)

data class SlettetReiseArbeidVilkår(
    val slettetPermanent: Boolean,
    val vilkår: ReiseArbeidVilkår,
)
