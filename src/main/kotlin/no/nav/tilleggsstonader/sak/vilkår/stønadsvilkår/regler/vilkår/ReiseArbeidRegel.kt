package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.BegrunnelseType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.NesteRegel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelSteg
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.Resultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SluttSvarRegel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SluttSvarRegel.Companion.IKKE_OPPFYLT_MED_PÅKREVD_BEGRUNNELSE
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.Vilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.jaNeiSvarRegel

class ReiseArbeidRegel :
    Vilkårsregel(
        vilkårType = VilkårType.REISE_ARBEID,
        regler =
            setOf(
                søknadsfrist,
                unntakFraSøknadsfrist,
                reiseformål(vedFormidlingFraUtlandet = false),
                reiseformål(vedFormidlingFraUtlandet = true),
                reiseavstand,
                kanReiseMedOffentligTransport,
                harDokumenterteUtgifterTilReisen,
                kanBrukePrivatBil,
                harBruktTaxi,
            ),
    ) {
    companion object {
        private val søknadsfrist =
            RegelSteg(
                regelId = RegelId.SØKER_FØR_REISEN,
                erHovedregel = true,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa = NesteRegel(regelId = RegelId.FORMÅL_MED_REISE_ARBEID, begrunnelseType = BegrunnelseType.VALGFRI),
                        hvisNei =
                            NesteRegel(regelId = RegelId.FORELIGGER_DET_UNNTAK_FOR_REISEN, begrunnelseType = BegrunnelseType.PÅKREVD),
                    ),
            )

        private val unntakFraSøknadsfrist =
            RegelSteg(
                regelId = RegelId.FORELIGGER_DET_UNNTAK_FOR_REISEN,
                erHovedregel = false,
                svarMapping =
                    mapOf(
                        SvarId.JA_MANGLENDE_ORIENTERING_OM_REISESTØNAD to
                            NesteRegel(regelId = RegelId.FORMÅL_MED_REISE_ARBEID, begrunnelseType = BegrunnelseType.PÅKREVD),
                        SvarId.JA_FORMIDLET_FRA_UTLANDET_TIL_ARBEID_I_NORGE to
                            NesteRegel(
                                regelId = RegelId.FORMÅL_MED_REISE_VED_FORMIDLING_FRA_UTLANDET,
                                begrunnelseType = BegrunnelseType.PÅKREVD,
                            ),
                        SvarId.NEI_INGEN_UNNTAK to IKKE_OPPFYLT_MED_PÅKREVD_BEGRUNNELSE,
                    ),
            )

        private fun reiseformål(vedFormidlingFraUtlandet: Boolean): RegelSteg {
            val gåVidere = NesteRegel(regelId = RegelId.REISEAVSTAND_MINST_50_KM_HVER_VEI, begrunnelseType = BegrunnelseType.VALGFRI)
            val gjelderBareVedTiltredelse = if (vedFormidlingFraUtlandet) IKKE_OPPFYLT_MED_PÅKREVD_BEGRUNNELSE else gåVidere
            return RegelSteg(
                regelId =
                    if (vedFormidlingFraUtlandet) {
                        RegelId.FORMÅL_MED_REISE_VED_FORMIDLING_FRA_UTLANDET
                    } else {
                        RegelId.FORMÅL_MED_REISE_ARBEID
                    },
                erHovedregel = false,
                svarMapping =
                    mapOf(
                        SvarId.INNKALLING_TIL_NAV_FOR_OPPFØLGING to gjelderBareVedTiltredelse,
                        SvarId.JOBBINTERVJU_ANNET_STED_ENN_BOSTEDET to gjelderBareVedTiltredelse,
                        SvarId.TILTREDELSE_PÅ_NYTT_ARBEIDSSTED to gåVidere,
                        SvarId.ANNET_REISEFORMÅL to IKKE_OPPFYLT_MED_PÅKREVD_BEGRUNNELSE,
                    ),
            )
        }

        private val reiseavstand =
            RegelSteg(
                regelId = RegelId.REISEAVSTAND_MINST_50_KM_HVER_VEI,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa =
                            NesteRegel(
                                regelId = RegelId.ROAH_KAN_REISE_MED_OFFENTLIG_TRANSPORT,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                            ),
                        hvisNei = IKKE_OPPFYLT_MED_PÅKREVD_BEGRUNNELSE,
                    ),
            )

        private val kanReiseMedOffentligTransport =
            RegelSteg(
                regelId = RegelId.ROAH_KAN_REISE_MED_OFFENTLIG_TRANSPORT,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa =
                            NesteRegel(
                                regelId = RegelId.ROAH_HAR_DOKUMENTERTE_UTGIFTER_TIL_REISEN,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                            ),
                        hvisNei = NesteRegel(regelId = RegelId.ROAH_KAN_BENYTTE_PRIVAT_BIL, begrunnelseType = BegrunnelseType.PÅKREVD),
                    ),
            )

        private val harDokumenterteUtgifterTilReisen =
            RegelSteg(
                regelId = RegelId.ROAH_HAR_DOKUMENTERTE_UTGIFTER_TIL_REISEN,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa =
                            SluttSvarRegel(
                                resultat = Resultat.OPPFYLT,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                                tilhørendeFaktaType = TypeVilkårFakta.REISE_ARBEID_OFFENTLIG_TRANSPORT,
                            ),
                        hvisNei = IKKE_OPPFYLT_MED_PÅKREVD_BEGRUNNELSE,
                    ),
            )

        private val kanBrukePrivatBil =
            RegelSteg(
                regelId = RegelId.ROAH_KAN_BENYTTE_PRIVAT_BIL,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa =
                            SluttSvarRegel(
                                resultat = Resultat.OPPFYLT,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                                tilhørendeFaktaType = TypeVilkårFakta.REISE_ARBEID_PRIVAT_BIL,
                            ),
                        hvisNei = NesteRegel(regelId = RegelId.ROAH_BENYTTET_TAXI, begrunnelseType = BegrunnelseType.PÅKREVD),
                    ),
            )

        private val harBruktTaxi =
            RegelSteg(
                regelId = RegelId.ROAH_BENYTTET_TAXI,
                erHovedregel = false,
                svarMapping =
                    jaNeiSvarRegel(
                        hvisJa =
                            SluttSvarRegel(
                                resultat = Resultat.OPPFYLT,
                                begrunnelseType = BegrunnelseType.VALGFRI,
                                tilhørendeFaktaType = TypeVilkårFakta.REISE_ARBEID_TAXI,
                            ),
                        hvisNei = IKKE_OPPFYLT_MED_PÅKREVD_BEGRUNNELSE,
                    ),
            )
    }
}
