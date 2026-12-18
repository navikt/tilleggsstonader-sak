package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto

data class SlettVilkårRequestDto(
    val kommentar: String? = null,
)

data class SlettVilkårDagligReisePiggdekkResultatDto(
    val slettetPermanent: Boolean,
    val vilkår: VilkårDagligReisePiggdekkDto,
)
