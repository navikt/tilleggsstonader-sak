package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.SvarOgBegrunnelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggRegelstrukturFraVilkårregel.tilRegelstruktur
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggVilkårFraSvar.byggDelvilkårsettFraSvarOgVilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkårsreglerForStønad
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class ReiseArbeidRegelTest {
    private val regel = vilkårsreglerForStønad(stønadstype = Stønadstype.REISE_ARBEID).single()
    private val søktFørReisen = mapOf(RegelId.SØKER_FØR_REISEN to svar(svar = SvarId.JA))
    private val søktEtterReisen = mapOf(RegelId.SØKER_FØR_REISEN to svar(svar = SvarId.NEI, begrunnelse = "Søkte etter reisen"))
    private val avstandOppfylt = RegelId.REISEAVSTAND_MINST_50_KM_HVER_VEI to svar(svar = SvarId.JA)
    private val offentligTransport =
        mapOf(
            RegelId.ROAH_KAN_REISE_MED_OFFENTLIG_TRANSPORT to svar(svar = SvarId.JA),
            RegelId.ROAH_HAR_DOKUMENTERTE_UTGIFTER_TIL_REISEN to svar(svar = SvarId.JA),
        )
    private val formidletFraUtlandet =
        RegelId.FORELIGGER_DET_UNNTAK_FOR_REISEN to
            svar(svar = SvarId.JA_FORMIDLET_FRA_UTLANDET_TIL_ARBEID_I_NORGE, begrunnelse = "Formidlet av Nav")

    @ParameterizedTest
    @EnumSource(
        value = SvarId::class,
        names = ["INNKALLING_TIL_NAV_FOR_OPPFØLGING", "JOBBINTERVJU_ANNET_STED_ENN_BOSTEDET", "TILTREDELSE_PÅ_NYTT_ARBEIDSSTED"],
    )
    fun `gyldige reiseformål kan oppfylles uten unntak når det ble søkt før reisen`(formål: SvarId) {
        val svar = søktFørReisen + (RegelId.FORMÅL_MED_REISE_ARBEID to svar(svar = formål)) + avstandOppfylt + offentligTransport

        assertThat(resultat(svar = svar)).isEqualTo(Vilkårsresultat.OPPFYLT)
    }

    @Test
    fun `annet reiseformål og reiser under avstandsgrensen er ikke oppfylt`() {
        val annetFormål =
            RegelId.FORMÅL_MED_REISE_ARBEID to svar(svar = SvarId.ANNET_REISEFORMÅL, begrunnelse = "Annet formål")
        val intervju = RegelId.FORMÅL_MED_REISE_ARBEID to svar(svar = SvarId.JOBBINTERVJU_ANNET_STED_ENN_BOSTEDET)
        val kortReise = RegelId.REISEAVSTAND_MINST_50_KM_HVER_VEI to svar(svar = SvarId.NEI, begrunnelse = "49 km hver vei")

        assertThat(resultat(svar = søktFørReisen + annetFormål)).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(resultat(svar = søktFørReisen + intervju + kortReise)).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
    }

    @Test
    fun `sen søknad uten unntak er ikke oppfylt men manglende orientering gir videre vurdering`() {
        val utenUnntak = RegelId.FORELIGGER_DET_UNNTAK_FOR_REISEN to svar(svar = SvarId.NEI_INGEN_UNNTAK, begrunnelse = "Ingen unntak")
        val mangletOrientering =
            RegelId.FORELIGGER_DET_UNNTAK_FOR_REISEN to
                svar(svar = SvarId.JA_MANGLENDE_ORIENTERING_OM_REISESTØNAD, begrunnelse = "Ikke orientert om stønad")
        val intervju = RegelId.FORMÅL_MED_REISE_ARBEID to svar(svar = SvarId.JOBBINTERVJU_ANNET_STED_ENN_BOSTEDET)

        assertThat(resultat(svar = søktEtterReisen + utenUnntak)).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(resultat(svar = søktEtterReisen + mangletOrientering + intervju + avstandOppfylt + offentligTransport))
            .isEqualTo(Vilkårsresultat.OPPFYLT)
    }

    @ParameterizedTest
    @EnumSource(
        value = SvarId::class,
        names = ["INNKALLING_TIL_NAV_FOR_OPPFØLGING", "JOBBINTERVJU_ANNET_STED_ENN_BOSTEDET"],
    )
    fun `unntaket for formidling fra utlandet gjelder ikke innkalling eller intervju`(formål: SvarId) {
        val svar =
            søktEtterReisen + formidletFraUtlandet +
                (RegelId.FORMÅL_MED_REISE_VED_FORMIDLING_FRA_UTLANDET to svar(svar = formål, begrunnelse = "Ikke tiltredelse"))

        assertThat(resultat(svar = svar)).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
    }

    @Test
    fun `unntaket for formidling fra utlandet kan oppfylles ved tiltredelse`() {
        val tiltredelse = RegelId.FORMÅL_MED_REISE_VED_FORMIDLING_FRA_UTLANDET to svar(svar = SvarId.TILTREDELSE_PÅ_NYTT_ARBEIDSSTED)
        val svar = søktEtterReisen + formidletFraUtlandet + tiltredelse + avstandOppfylt + offentligTransport

        assertThat(resultat(svar = svar)).isEqualTo(Vilkårsresultat.OPPFYLT)
    }

    @Test
    fun `regelstrukturen velger fakta for den oppfylte transportgrenen`() {
        val struktur = regel.tilRegelstruktur()
        val forventetFaktatype =
            mapOf(
                RegelId.ROAH_HAR_DOKUMENTERTE_UTGIFTER_TIL_REISEN to TypeVilkårFakta.REISE_ARBEID_OFFENTLIG_TRANSPORT,
                RegelId.ROAH_KAN_BENYTTE_PRIVAT_BIL to TypeVilkårFakta.REISE_ARBEID_PRIVAT_BIL,
                RegelId.ROAH_BENYTTET_TAXI to TypeVilkårFakta.REISE_ARBEID_TAXI,
            )

        forventetFaktatype.forEach { (regelId, faktatype) ->
            val svar = struktur.getValue(regelId).svaralternativer.single { it.svarId == SvarId.JA }
            assertThat(svar.tilhørendeFaktaType).isEqualTo(faktatype)
        }
    }

    private fun resultat(svar: Map<RegelId, SvarOgBegrunnelse>) =
        byggDelvilkårsettFraSvarOgVilkårsregel(vilkårsregel = regel, svar = svar).single().resultat

    private fun svar(
        svar: SvarId,
        begrunnelse: String? = null,
    ) = SvarOgBegrunnelse(svar = svar, begrunnelse = begrunnelse)
}
