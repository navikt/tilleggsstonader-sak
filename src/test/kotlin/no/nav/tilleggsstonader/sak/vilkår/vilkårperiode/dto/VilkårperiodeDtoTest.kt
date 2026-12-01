package no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.sak.vedtak.læremidler.domain.Studienivå
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.faktaOgVurderingAktivitetPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.faktaOgVurderingMålgruppe
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.målgruppe
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.vurderingDekketAvAnnetRegelverk
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.vurderingMedlemskap
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.MålgruppeType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaAktivitetLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaVurderingRepositoryTestdata
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.ResultatDelvilkårperiode.IKKE_OPPFYLT
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.ResultatDelvilkårperiode.OPPFYLT
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UtdanningLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingDekketAvAnnetRegelverk
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingHarRettTilUtstyrsstipend
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingHarUtgifter
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingLønnet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingMedlemskap
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingMottarSykepengerForFulltidsstilling
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingerUtdanningLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.alleEnumTyperFaktaOgVurdering
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

class VilkårperiodeDtoTest {
    @Test
    fun `skal validere at periode er gyldig`() {
        assertThatThrownBy {
            målgruppe(
                fom = LocalDate.now(),
                tom = LocalDate.now().minusDays(1),
            ).tilDto()
        }.hasMessageContaining("Til-og-med før fra-og-med")
    }

    @Nested
    inner class MappingAvVurdering {
        @Test
        fun `skal mappe vurdering fra vilkår`() {
            val målgruppe =
                målgruppe(
                    begrunnelse = "begrunnelse",
                    faktaOgVurdering =
                        faktaOgVurderingMålgruppe(
                            type = MålgruppeType.NEDSATT_ARBEIDSEVNE,
                            medlemskap = vurderingMedlemskap(svar = SvarJaNei.JA),
                            dekketAvAnnetRegelverk = vurderingDekketAvAnnetRegelverk(svar = SvarJaNei.JA),
                        ),
                ).tilDto()

            val faktaOgVurderinger = (målgruppe.faktaOgVurderinger as MålgruppeFaktaOgVurderingerDto)

            with(faktaOgVurderinger) {
                assertThat(medlemskap).isNotNull
                assertThat(medlemskap?.svar).isEqualTo(SvarJaNei.JA)
                assertThat(medlemskap?.resultat).isEqualTo(OPPFYLT)
                assertThat(utgifterDekketAvAnnetRegelverk).isNotNull
                assertThat(utgifterDekketAvAnnetRegelverk?.svar).isEqualTo(SvarJaNei.JA)
                assertThat(utgifterDekketAvAnnetRegelverk?.resultat).isEqualTo(IKKE_OPPFYLT)
            }
        }
    }

    @Nested
    inner class MappingAvFaktaOgVurderinger {
        @Test
        fun `aktivitetspenger eksponerer alder og implisitte vurderinger med læremiddelunntaket`() {
            alleEnumTyperFaktaOgVurdering
                .filter { (_, type) -> type.vilkårperiodeType == MålgruppeType.AKTIVITETSPENGER }
                .forEach { (stønadstype, type) ->
                    val faktaOgVurdering = FaktaVurderingRepositoryTestdata.forType(type)
                    val medlemskap = VurderingDto(SvarJaNei.JA_IMPLISITT, OPPFYLT)
                    val annenDekning = VurderingDto(SvarJaNei.NEI, OPPFYLT)
                    val alder = VurderingDto(SvarJaNei.JA, OPPFYLT)
                    val sykepenger = VurderingDto(SvarJaNei.NEI_IMPLISITT, OPPFYLT)
                    val forventet =
                        when (stønadstype) {
                            Stønadstype.LÆREMIDLER ->
                                MålgruppeLæremidlerFaktaOgVurderingerDto(
                                    medlemskap = medlemskap,
                                    utgifterDekketAvAnnetRegelverk = annenDekning,
                                    aldersvilkår = alder,
                                )
                            Stønadstype.FLYTTING_TSO ->
                                MålgruppeFlyttingTsoFaktaOgVurderingerDto(
                                    medlemskap = medlemskap,
                                    utgifterDekketAvAnnetRegelverk = annenDekning,
                                    aldersvilkår = alder,
                                    mottarSykepengerForFulltidsstilling = sykepenger,
                                    lønnet = VurderingDto(SvarJaNei.NEI, OPPFYLT),
                                )
                            else ->
                                MålgruppeFaktaOgVurderingerDto(
                                    medlemskap = medlemskap,
                                    utgifterDekketAvAnnetRegelverk = annenDekning,
                                    aldersvilkår = alder,
                                    mottarSykepengerForFulltidsstilling = sykepenger,
                                )
                        }

                    assertThat(faktaOgVurdering.tilFaktaOgVurderingDto()).isEqualTo(forventet)
                }
        }

        @Test
        fun `mapper ut faktaOgVurderinger for målgruppe`() {
            val målgruppe =
                målgruppe(
                    begrunnelse = "Begrunnelse",
                    faktaOgVurdering =
                        faktaOgVurderingMålgruppe(
                            type = MålgruppeType.NEDSATT_ARBEIDSEVNE,
                            medlemskap = VurderingMedlemskap(svar = SvarJaNei.JA),
                            dekketAvAnnetRegelverk = VurderingDekketAvAnnetRegelverk(svar = SvarJaNei.JA),
                            mottarSykepengerForFulltidsstilling = VurderingMottarSykepengerForFulltidsstilling(SvarJaNei.NEI),
                        ),
                ).tilDto()

            assertThat(målgruppe.faktaOgVurderinger).isEqualTo(
                MålgruppeFaktaOgVurderingerDto(
                    medlemskap = VurderingDto(svar = SvarJaNei.JA, resultat = OPPFYLT),
                    utgifterDekketAvAnnetRegelverk = VurderingDto(SvarJaNei.JA, resultat = IKKE_OPPFYLT),
                    aldersvilkår = VurderingDto(svar = SvarJaNei.JA, resultat = OPPFYLT),
                    mottarSykepengerForFulltidsstilling = VurderingDto(SvarJaNei.NEI, resultat = OPPFYLT),
                ),
            )
        }

        @Test
        fun `mapper ut faktaOgVurderinger for tiltak pass av barn`() {
            val tiltakPassAvBarn =
                VilkårperiodeTestUtil
                    .aktivitet(
                        faktaOgVurdering =
                            faktaOgVurderingAktivitetPassAvBarn(
                                type = AktivitetType.TILTAK,
                                aktivitetsdager = 3,
                                lønnet = VurderingLønnet(svar = SvarJaNei.NEI),
                            ),
                    ).tilDto()

            assertThat(tiltakPassAvBarn.faktaOgVurderinger).isEqualTo(
                AktivitetPassAvBarnFaktaOgVurderingerDto(
                    aktivitetsdager = 3,
                    lønnet = VurderingDto(SvarJaNei.NEI, resultat = OPPFYLT),
                ),
            )
        }

        @Test
        fun `mapper ut faktaOgVurderinger for utdanning læremidler`() {
            val utdanningLæremidler =
                VilkårperiodeTestUtil
                    .aktivitet(
                        faktaOgVurdering =
                            UtdanningLæremidler(
                                fakta = FaktaAktivitetLæremidler(prosent = 60, studienivå = Studienivå.VIDEREGÅENDE),
                                vurderinger =
                                    VurderingerUtdanningLæremidler(
                                        harUtgifter = VurderingHarUtgifter(SvarJaNei.JA),
                                        harRettTilUtstyrsstipend =
                                            VurderingHarRettTilUtstyrsstipend(
                                                SvarJaNei.NEI,
                                            ),
                                    ),
                            ),
                    ).tilDto()

            assertThat(utdanningLæremidler.faktaOgVurderinger).isEqualTo(
                AktivitetLæremidlerFaktaOgVurderingerDto(
                    prosent = 60,
                    studienivå = Studienivå.VIDEREGÅENDE,
                    harUtgifter = VurderingDto(svar = SvarJaNei.JA, resultat = OPPFYLT),
                    harRettTilUtstyrsstipend = VurderingDto(svar = SvarJaNei.NEI, resultat = OPPFYLT),
                ),
            )
        }
    }
}
