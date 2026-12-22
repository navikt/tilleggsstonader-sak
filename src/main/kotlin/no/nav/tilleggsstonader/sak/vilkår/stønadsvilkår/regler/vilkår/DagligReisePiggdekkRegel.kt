package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.BegrunnelseType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelSteg
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.Resultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SluttSvarRegel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.Vilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.jaNeiSvarRegel

class DagligReisePiggdekkRegel :
    Vilkårsregel(
        vilkårType = VilkårType.DAGLIG_REISE_PIGGDEKK,
        regler = setOf(HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT),
    ) {
    companion object {
        private val HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT =
            RegelSteg(
                regelId = RegelId.HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT,
                erHovedregel = true,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa =
                            SluttSvarRegel(
                                resultat = Resultat.OPPFYLT,
                                begrunnelseType = BegrunnelseType.PÅKREVD,
                                tilhørendeFaktaType = TypeVilkårFakta.DAGLIG_REISE_PIGGDEKK,
                            ),
                        hvisNei =
                            SluttSvarRegel(
                                resultat = Resultat.IKKE_OPPFYLT,
                                begrunnelseType = BegrunnelseType.PÅKREVD,
                                tilhørendeFaktaType = TypeVilkårFakta.DAGLIG_REISE_PIGGDEKK,
                            ),
                    ),
            )
    }
}
