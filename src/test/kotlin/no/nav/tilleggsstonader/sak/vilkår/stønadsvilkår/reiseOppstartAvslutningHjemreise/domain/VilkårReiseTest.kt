package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.NødvendigUtgift
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.aktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.time.LocalDate

class VilkårReiseTest {
    @Nested
    inner class Tom {
        @ParameterizedTest
        @EnumSource(value = TypeReiseformål::class, names = ["OPPSTART", "AVSLUTNING"])
        fun `oppstart og avslutning må ha tom lik fom`(typeReiseformål: TypeReiseformål) {
            assertThat(reise(typeReiseformål, tom = 10 februar 2026).harGyldigTom()).isTrue()
            assertThatThrownBy { reise(typeReiseformål, tom = 11 februar 2026) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Tom kan ikke settes til noe annet enn lik fom for $typeReiseformål")
        }

        @Test
        fun `hjemreise kan vare over flere dager`() {
            assertThat(reise(TypeReiseformål.HJEMREISE, tom = 20 februar 2026).harGyldigTom()).isTrue()
        }
    }

    @Nested
    inner class Utgift {
        @Test
        fun `offentlig transport med positiv utgift er gyldig`() {
            val reise =
                reise(
                    TypeReiseformål.OPPSTART,
                    fakta =
                        FaktaOffentligTransport(
                            typeReiseformål = TypeReiseformål.OPPSTART,
                            nødvendigUtgift = NødvendigUtgift(erUtgiftenNødvendig = SvarJaNei.JA, begrunnelse = null),
                            utgifterOffentligTransport = 100.toBigDecimal(),
                        ),
                )

            assertThat(reise.harNegativUtgift()).isFalse()
        }

        @Test
        fun `reise uten offentlig transport har ingen utgift å sjekke`() {
            assertThat(reise(TypeReiseformål.OPPSTART).harNegativUtgift()).isFalse()
        }
    }

    @Nested
    inner class Aktivitet {
        private val reise = reise(TypeReiseformål.HJEMREISE, tom = 20 februar 2026)

        @Test
        fun `reise uten aktivitet avvises`() {
            assertThatThrownBy { reise.valider(aktivitet = null, andreReiser = emptyList()) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Aktiviteten finnes ikke")
        }
    }

    @Nested
    inner class Overlapp {
        private val hjemreise = reise(TypeReiseformål.HJEMREISE, fom = 1 februar 2026, tom = 5 februar 2026)

        @Test
        fun `reiser med ulikt formål som overlapper, også på én felles dag, overlapper`() {
            val oppstart = reise(TypeReiseformål.OPPSTART, fom = 10 februar 2026)

            assertThat(reise(TypeReiseformål.OPPSTART, fom = 1 februar 2026).overlapperMed(hjemreise)).isTrue()
            assertThat(reise(TypeReiseformål.AVSLUTNING, fom = 10 februar 2026).overlapperMed(oppstart)).isTrue()
        }

        @Test
        fun `reiser med samme formål som overlapper delvis, overlapper`() {
            assertThat(reise(TypeReiseformål.HJEMREISE, fom = 3 februar 2026, tom = 8 februar 2026).overlapperMed(hjemreise))
                .isTrue()
        }

        @Test
        fun `reiser med samme formål og lik periode, som ikke overlapper, er slettet eller er seg selv, overlapper ikke`() {
            val slettet =
                reise(
                    TypeReiseformål.OPPSTART,
                    fom = 1 februar 2026,
                    status = VilkårStatus.SLETTET,
                    egenVurdering = Vilkårsresultat.SLETTET,
                    slettetKommentar = "slettet",
                )

            assertThat(reise(TypeReiseformål.HJEMREISE, fom = 1 februar 2026, tom = 5 februar 2026).overlapperMed(hjemreise))
                .isFalse()
            assertThat(reise(TypeReiseformål.AVSLUTNING, fom = 6 februar 2026).overlapperMed(hjemreise)).isFalse()
            assertThat(reise(TypeReiseformål.AVSLUTNING, fom = 1 februar 2026).overlapperMed(slettet)).isFalse()
            assertThat(reise(TypeReiseformål.HJEMREISE, fom = 2 februar 2026, id = hjemreise.id).overlapperMed(hjemreise)).isFalse()
        }

        @Test
        fun `reise som overlapper en annen reise avvises`() {
            val aktivitet =
                aktivitet(
                    behandlingId = BehandlingId.random(),
                    fom = 1 januar 2026,
                    tom = 31 mars 2026,
                    resultat = ResultatVilkårperiode.OPPFYLT,
                )

            assertThatThrownBy {
                reise(TypeReiseformål.OPPSTART, fom = 1 februar 2026).valider(aktivitet = aktivitet, andreReiser = listOf(hjemreise))
            }.isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Reisen overlapper i tid med en annen reise")
        }
    }

    private fun reise(
        typeReiseformål: TypeReiseformål,
        fom: LocalDate = 10 februar 2026,
        tom: LocalDate = fom,
        fakta: FaktaReiseROAH = FaktaUbestemtType(typeReiseformål = typeReiseformål),
        id: VilkårId = VilkårId.random(),
        status: VilkårStatus = VilkårStatus.NY,
        egenVurdering: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
        slettetKommentar: String? = null,
    ) = VilkårReise(
        id = id,
        reiseId = ReiseId.random(),
        fom = fom,
        tom = tom,
        egenVurdering = egenVurdering,
        paraplyvilkåretsResultat = Vilkårsresultat.OPPFYLT,
        status = status,
        delvilkårsett = emptyList(),
        fakta = fakta,
        slettetKommentar = slettetKommentar,
    )
}
