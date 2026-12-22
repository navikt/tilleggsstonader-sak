package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.sak.util.Applikasjonsversjon
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.VilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.DelvilkårWrapper
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReisePiggdekk as FaktaDagligReisePiggdekkDb

object VilkårDagligReisePiggdekkMapper {
    fun Vilkår.mapTilVilkårDagligReisePiggdekk() =
        VilkårDagligReisePiggdekk(
            id = id,
            globalId = globalId,
            behandlingId = behandlingId,
            fom = this.fom ?: error("Forventer at fom er satt"),
            tom = this.tom ?: error("Forventer at tom er satt"),
            resultat = this.resultat,
            status = this.status,
            delvilkårsett = this.delvilkårsett,
            fakta = this.fakta.mapTilFaktaDagligReisePiggdekk(),
            slettetKommentar = this.slettetKommentar,
            privatBilVilkårGlobalId = this.parentVilkår ?: feil("Piggdekkvilkår $id mangler kobling til privat bil-vilkår"),
        )

    fun VilkårDagligReisePiggdekk.mapTilVilkår() =
        Vilkår(
            id = this.id,
            globalId = this.globalId,
            parentVilkår = this.privatBilVilkårGlobalId,
            behandlingId = this.behandlingId,
            fom = this.fom,
            tom = this.tom,
            resultat = this.resultat,
            status = this.status,
            type = VilkårType.DAGLIG_REISE_PIGGDEKK,
            delvilkårwrapper = DelvilkårWrapper(this.delvilkårsett),
            fakta = this.fakta?.mapTilVilkårFakta(),
            opphavsvilkår = null,
            erFremtidigUtgift = false,
            gitVersjon = Applikasjonsversjon.versjon,
        )

    private fun VilkårFakta?.mapTilFaktaDagligReisePiggdekk(): FaktaDagligReisePiggdekk? =
        when (this) {
            is FaktaDagligReisePiggdekkDb -> this.mapTilFakta()
            null -> null
            else -> feil("Ugyldig fakta for daglig reise piggdekk")
        }

    private fun FaktaDagligReisePiggdekkDb.mapTilFakta() =
        FaktaDagligReisePiggdekk(
            vurderingBilligsteOblat = this.vurderingBilligsteOblat,
            typeOblat = this.typeOblat,
            beløp = this.beløp,
        )

    private fun FaktaDagligReisePiggdekk.mapTilVilkårFakta() =
        FaktaDagligReisePiggdekkDb(
            vurderingBilligsteOblat = this.vurderingBilligsteOblat,
            typeOblat = this.typeOblat,
            beløp = this.beløp,
        )
}
