package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.BegrunnelseType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.NesteRegel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelSteg
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.Resultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SluttSvarRegel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.Vilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.jaNeiSvarRegel

class FlyttingTsrRegel :
    Vilkårsregel(
        vilkårType = VilkårType.FLYTTING_TSR,
        regler =
            setOf(
                SØKER_FØR_FLYTTING_ER_GJENNOMFØRT,
                HAR_FÅTT_ORIENTERING_OM_FLYTTESTØNAD,
                ER_FRA_ANNET_LAND_OG_FORMIDLET_TIL_ARBEID_I_NORGE,
                HAR_UTGIFTER_TIL_FLYTTING,
                MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID,
                HVORDAN_SKAL_BRUKER_FLYTTE,
            ),
    ) {
    companion object {
        private val ikkeOppfyltUtenFlyttefakta =
            SluttSvarRegel(
                resultat = Resultat.IKKE_OPPFYLT,
                begrunnelseType = BegrunnelseType.PÅKREVD,
                tilhørendeFaktaType = TypeVilkårFakta.FLYTTING_UBESTEMT,
            )

        private val HVORDAN_SKAL_BRUKER_FLYTTE =
            RegelSteg(
                regelId = RegelId.HVORDAN_SKAL_BRUKER_FLYTTE,
                erHovedregel = false,
                svarMapping =
                    mapOf(
                        SvarId.FLYTTEBYRÅ to
                            SluttSvarRegel(
                                resultat = Resultat.OPPFYLT,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                                tilhørendeFaktaType = TypeVilkårFakta.FLYTTING_FLYTTEBYRÅ,
                            ),
                        SvarId.FLYTTER_SELV to
                            SluttSvarRegel(
                                resultat = Resultat.OPPFYLT,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                                tilhørendeFaktaType = TypeVilkårFakta.FLYTTING_FLYTTE_SELV,
                            ),
                    ),
            )

        private val MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID =
            RegelSteg(
                regelId = RegelId.MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(HVORDAN_SKAL_BRUKER_FLYTTE.regelId, BegrunnelseType.PÅKREVD),
                        hvisNei = ikkeOppfyltUtenFlyttefakta,
                    ),
            )

        private val HAR_UTGIFTER_TIL_FLYTTING =
            RegelSteg(
                regelId = RegelId.HAR_UTGIFTER_TIL_FLYTTING,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID.regelId, BegrunnelseType.VALGFRI),
                        hvisNei =
                            SluttSvarRegel(
                                resultat = Resultat.IKKE_OPPFYLT,
                                begrunnelseType = BegrunnelseType.PÅKREVD,
                            ),
                    ),
            )

        private val ER_FRA_ANNET_LAND_OG_FORMIDLET_TIL_ARBEID_I_NORGE =
            RegelSteg(
                regelId = RegelId.ER_FRA_ANNET_LAND_OG_FORMIDLET_TIL_ARBEID_I_NORGE,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(HAR_UTGIFTER_TIL_FLYTTING.regelId, BegrunnelseType.PÅKREVD),
                        hvisNei =
                            SluttSvarRegel(
                                resultat = Resultat.IKKE_OPPFYLT,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                                tilhørendeFaktaType = TypeVilkårFakta.FLYTTING_UBESTEMT,
                            ),
                    ),
            )

        private val HAR_FÅTT_ORIENTERING_OM_FLYTTESTØNAD =
            RegelSteg(
                regelId = RegelId.HAR_FÅTT_ORIENTERING_OM_FLYTTESTØNAD,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa =
                            NesteRegel(
                                ER_FRA_ANNET_LAND_OG_FORMIDLET_TIL_ARBEID_I_NORGE.regelId,
                                BegrunnelseType.VALGFRI,
                            ),
                        hvisNei = NesteRegel(HAR_UTGIFTER_TIL_FLYTTING.regelId, BegrunnelseType.PÅKREVD),
                    ),
            )

        private val SØKER_FØR_FLYTTING_ER_GJENNOMFØRT =
            RegelSteg(
                regelId = RegelId.SØKER_FØR_FLYTTING_ER_GJENNOMFØRT,
                erHovedregel = true,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(HAR_UTGIFTER_TIL_FLYTTING.regelId, BegrunnelseType.VALGFRI),
                        hvisNei = NesteRegel(HAR_FÅTT_ORIENTERING_OM_FLYTTESTØNAD.regelId, BegrunnelseType.VALGFRI),
                    ),
            )
    }
}
