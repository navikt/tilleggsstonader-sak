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
                HVORDAN_SKAL_BRUKER_FLYTTE,
                HAR_UTGIFTER_TIL_FLYTTING,
                MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_OPPFYLT,
                MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_IKKE_OPPFYLT,
                FORELIGGER_DET_UNNTAK,
                SØKER_FØR_FLYTTING_ER_GJENNOMFØRT,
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

        private val HAR_UTGIFTER_TIL_FLYTTING =
            RegelSteg(
                regelId = RegelId.HAR_UTGIFTER_TIL_FLYTTING,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(HVORDAN_SKAL_BRUKER_FLYTTE.regelId, BegrunnelseType.VALGFRI),
                        hvisNei =
                            SluttSvarRegel(
                                resultat = Resultat.IKKE_OPPFYLT,
                                begrunnelseType = BegrunnelseType.PÅKREVD,
                            ),
                    ),
            )

        private val MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_IKKE_OPPFYLT =
            RegelSteg(
                regelId = RegelId.MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_IKKE_OPPFYLT,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = ikkeOppfyltUtenFlyttefakta,
                        hvisNei = ikkeOppfyltUtenFlyttefakta,
                    ),
            )

        private val MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_OPPFYLT =
            RegelSteg(
                regelId = RegelId.MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_OPPFYLT,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(HAR_UTGIFTER_TIL_FLYTTING.regelId, BegrunnelseType.PÅKREVD),
                        hvisNei = ikkeOppfyltUtenFlyttefakta,
                    ),
            )

        private val FORELIGGER_DET_UNNTAK =
            RegelSteg(
                regelId = RegelId.FORELIGGER_DET_UNNTAK,
                erHovedregel = false,
                svarMapping =
                    mapOf(
                        SvarId.JA_IKKE_TILSTREKKELIG_ORIENTERING to
                            NesteRegel(MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_OPPFYLT.regelId, BegrunnelseType.PÅKREVD),
                        SvarId.JA_FRA_ANNET_LAND_ARBEID_I_NORGE to
                            NesteRegel(MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_OPPFYLT.regelId, BegrunnelseType.PÅKREVD),
                        SvarId.NEI_INGEN_UNNTAK to
                            NesteRegel(MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_IKKE_OPPFYLT.regelId, BegrunnelseType.VALGFRI),
                    ),
            )

        private val SØKER_FØR_FLYTTING_ER_GJENNOMFØRT =
            RegelSteg(
                regelId = RegelId.SØKER_FØR_FLYTTING_ER_GJENNOMFØRT,
                erHovedregel = true,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(MÅ_FLYTTE_FOR_Å_STARTE_I_ARBEID_OPPFYLT.regelId, BegrunnelseType.VALGFRI),
                        hvisNei = NesteRegel(FORELIGGER_DET_UNNTAK.regelId, BegrunnelseType.PÅKREVD),
                    ),
            )
    }
}
