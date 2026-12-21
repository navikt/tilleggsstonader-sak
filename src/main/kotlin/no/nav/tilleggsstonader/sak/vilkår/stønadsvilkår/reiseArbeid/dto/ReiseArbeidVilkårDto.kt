package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto

import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Delvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.SvarOgBegrunnelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import java.time.LocalDate

data class LagreReiseArbeidVilkår(
    val reisedato: LocalDate,
    val svar: Map<RegelId, SvarOgBegrunnelse>,
    val fakta: ReiseArbeidVilkårFaktaDto,
)

data class ReiseArbeidVilkårDto(
    val id: VilkårId,
    val reisedato: LocalDate,
    val resultat: Vilkårsresultat,
    val status: VilkårStatus,
    val delvilkårsett: List<Delvilkår>,
    val fakta: ReiseArbeidVilkårFaktaDto,
    val kanSlettesPermanent: Boolean,
    val slettetKommentar: String?,
)

data class SlettReiseArbeidVilkår(
    val kommentar: String? = null,
)

data class SlettReiseArbeidVilkårResultat(
    val slettetPermanent: Boolean,
    val vilkår: ReiseArbeidVilkårDto,
)
