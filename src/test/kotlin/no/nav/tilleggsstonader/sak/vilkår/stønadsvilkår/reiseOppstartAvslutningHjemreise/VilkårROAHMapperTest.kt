package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.tilParaplyvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class VilkårROAHMapperTest {
    private val behandlingId = BehandlingId.random()
    private val aktivitetId = VilkårperiodeGlobalId.random()

    @Test
    fun `reiser legges i paraplyvilkåret de peker på`() {
        val paraply = paraply()
        val reise = reise(parentVilkår = paraply.globalId!!)

        val paraplyvilkår = listOf(paraply, reise).tilParaplyvilkår().single()

        assertThat(paraplyvilkår.reiser.map { it.id }).containsExactly(reise.id)
    }

    @Test
    fun `slettet reise som peker på et paraplyvilkår som ikke finnes, ignoreres`() {
        val paraply = paraply()
        val slettetReise =
            reise(parentVilkår = VilkårGlobalId.random()).copy(
                status = VilkårStatus.SLETTET,
                resultat = Vilkårsresultat.SLETTET,
                slettetKommentar = "slettet",
            )

        val paraplyvilkår = listOf(paraply, slettetReise).tilParaplyvilkår().single()

        assertThat(paraplyvilkår.reiser).isEmpty()
    }

    @Test
    fun `reise som ikke er slettet og peker på et paraplyvilkår som ikke finnes, gir feil`() {
        val reise = reise(parentVilkår = VilkårGlobalId.random())

        assertThatThrownBy { listOf(paraply(), reise).tilParaplyvilkår() }
            .isInstanceOf(Feil::class.java)
            .hasMessageContaining("Fant reiser som ikke hører til et paraplyvilkår i behandlingen")
    }

    @Test
    fun `reise under paraplyvilkår som ikke er oppfylt, får resultat ikke oppfylt`() {
        val paraply = paraply().copy(resultat = Vilkårsresultat.IKKE_OPPFYLT)
        val reise = reise(parentVilkår = paraply.globalId!!).copy(resultat = Vilkårsresultat.OPPFYLT)

        val paraplyvilkår = listOf(paraply, reise).tilParaplyvilkår().single()

        assertThat(paraplyvilkår.reiser.single().resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
    }

    @Test
    fun `reise under oppfylt paraplyvilkår, og slettet reise, beholder sitt eget resultat`() {
        val paraply = paraply()
        val ikkeOppfyltReise = reise(parentVilkår = paraply.globalId!!).copy(resultat = Vilkårsresultat.IKKE_OPPFYLT)
        val ikkeOppfyltParaply = paraply().copy(resultat = Vilkårsresultat.IKKE_OPPFYLT)
        val slettetReise =
            reise(parentVilkår = ikkeOppfyltParaply.globalId!!).copy(
                status = VilkårStatus.SLETTET,
                resultat = Vilkårsresultat.SLETTET,
                slettetKommentar = "slettet",
            )

        assertThat(
            listOf(paraply, ikkeOppfyltReise)
                .tilParaplyvilkår()
                .single()
                .reiser
                .single()
                .resultat,
        ).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(
            listOf(ikkeOppfyltParaply, slettetReise)
                .tilParaplyvilkår()
                .single()
                .reiser
                .single()
                .resultat,
        ).isEqualTo(Vilkårsresultat.SLETTET)
    }

    private fun paraply(): Vilkår =
        vilkår(
            behandlingId = behandlingId,
            type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
            fom = 1 februar 2026,
            tom = 28 februar 2026,
            fakta =
                FaktaROAHMidlertidigBosted(
                    aktivitetId = aktivitetId,
                    fraAdresse = "Fra",
                    tilAdresse = "Til",
                    antallHjemreiserOrdinærKvote = 6,
                    begrunnelseAntallHjemreiser = "Begrunnelse",
                ),
        )

    private fun reise(parentVilkår: VilkårGlobalId): Vilkår =
        vilkår(
            behandlingId = behandlingId,
            type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
            parentVilkår = parentVilkår,
            fom = 10 februar 2026,
            tom = 10 februar 2026,
            fakta =
                FaktaROAHUbestemt(
                    reiseId = ReiseId.random(),
                    aktivitetId = aktivitetId,
                    typeReiseformål = TypeReiseformål.AVSLUTNING,
                ),
        )
}
