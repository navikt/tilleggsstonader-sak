package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.utils.dato.april
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.aktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

class VilkårMidlertidigBostedTest {
    private val behandlingId = BehandlingId.random()
    private val aktivitetId = VilkårperiodeGlobalId.random()
    private val aktivitet =
        aktivitet(behandlingId = behandlingId, fom = 1 januar 2026, tom = 31 mars 2026, resultat = ResultatVilkårperiode.OPPFYLT)

    @Nested
    inner class AntallHjemreiser {
        @Test
        fun `oppfylt paraplyvilkår krever antall hjemreiser`() {
            assertThatThrownBy { paraply(fakta = fakta(antall = null)) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Antall hjemreiser innenfor ordinær kvote må fylles ut")
        }

        @Test
        fun `oppfylt paraplyvilkår krever begrunnelse for antall hjemreiser`() {
            assertThatThrownBy { paraply(fakta = fakta(begrunnelse = " ")) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Begrunnelse for antall hjemreiser må fylles ut")
        }

        @Test
        fun `oppfylt paraplyvilkår med antall hjemreiser og begrunnelse er gyldig`() {
            assertThatCode { paraply() }.doesNotThrowAnyException()
        }

        @Test
        fun `ikke oppfylt paraplyvilkår krever ikke antall hjemreiser`() {
            assertThatCode {
                paraply(resultat = Vilkårsresultat.IKKE_OPPFYLT, fakta = fakta(antall = null, begrunnelse = null))
            }.doesNotThrowAnyException()
        }
    }

    @Nested
    inner class Aktivitet {
        @Test
        fun `paraplyvilkår uten aktivitet avvises`() {
            assertThatThrownBy { paraply().valider(aktivitet = null, andreParaplyvilkår = emptyList(), reiser = emptyList()) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Aktiviteten finnes ikke")
        }

        @Test
        fun `paraplyvilkår utenfor aktiviteten avvises`() {
            assertThatThrownBy { paraply(tom = 1 april 2026).valider(aktivitet, emptyList(), emptyList()) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Aktiviteten er ikke oppfylt hele vilkårperioden")
        }
    }

    @Nested
    inner class Overlapp {
        @Test
        fun `paraplyvilkår som overlapper et annet på samme aktivitet avvises`() {
            val eksisterende = paraply(fom = 1 februar 2026, tom = 15 februar 2026)

            assertThatThrownBy {
                paraply(fom = 15 februar 2026, tom = 28 februar 2026).valider(aktivitet, listOf(eksisterende), emptyList())
            }.isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("overlapper med en annen periode hvor bruker bor borte")
        }

        @Test
        fun `paraplyvilkår som grenser til, er på annen aktivitet, er slettet eller er seg selv, er gyldig`() {
            val eksisterende = paraply(fom = 1 februar 2026, tom = 15 februar 2026)
            val annenAktivitet = paraply(aktivitetId = VilkårperiodeGlobalId.random())
            val slettet = paraply().copy(status = VilkårStatus.SLETTET)

            assertThatCode {
                paraply(fom = 16 februar 2026, tom = 28 februar 2026).valider(aktivitet, listOf(eksisterende), emptyList())
                paraply().valider(aktivitet, listOf(annenAktivitet, slettet), emptyList())
                eksisterende
                    .copy(fom = 10 februar 2026, tom = 20 februar 2026)
                    .valider(aktivitet, listOf(eksisterende), emptyList())
            }.doesNotThrowAnyException()
        }
    }

    @Nested
    inner class Reiser {
        @Test
        fun `periode som inneholder reisene er gyldig, også på grensene`() {
            assertThatCode {
                paraply(fom = 1 februar 2026, tom = 15 februar 2026)
                    .valider(aktivitet, emptyList(), listOf(reise(1 februar 2026), reise(15 februar 2026)))
            }.doesNotThrowAnyException()
        }

        @Test
        fun `periode som utelater en reise avvises`() {
            assertThatThrownBy {
                paraply(fom = 1 februar 2026, tom = 15 februar 2026)
                    .valider(aktivitet, emptyList(), listOf(reise(10 februar 2026), reise(20 februar 2026)))
            }.isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("1 reise(r) ville havnet utenfor")
        }

        @Test
        fun `slettede reiser utenfor perioden ignoreres`() {
            assertThatCode {
                paraply(fom = 1 februar 2026, tom = 15 februar 2026)
                    .valider(aktivitet, emptyList(), listOf(reise(20 februar 2026).copy(status = VilkårStatus.SLETTET)))
            }.doesNotThrowAnyException()
        }

        @Test
        fun `paraply kan ikke ha annen aktivitet enn reisene`() {
            assertThatThrownBy {
                paraply().valider(aktivitet, emptyList(), listOf(reise(10 februar 2026, aktivitetId = VilkårperiodeGlobalId.random())))
            }.isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Aktiviteten kan ikke endres")
        }
    }

    @Nested
    inner class KanSlettes {
        @Test
        fun `paraplyvilkår med reiser kan ikke slettes`() {
            assertThatThrownBy { paraply().validerKanSlettes(listOf(reise(10 februar 2026))) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("har reiser knyttet til seg og kan ikke slettes")
        }

        @Test
        fun `paraplyvilkår uten reiser eller med bare slettede reiser kan slettes`() {
            assertThatCode {
                paraply().validerKanSlettes(emptyList())
                paraply().validerKanSlettes(listOf(reise(10 februar 2026).copy(status = VilkårStatus.SLETTET)))
            }.doesNotThrowAnyException()
        }
    }

    @Nested
    inner class Reise {
        private val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)

        @Test
        fun `reise innenfor perioden er gyldig, også på grensene`() {
            assertThatCode { paraply.validerReise(Datoperiode(1 februar 2026, 28 februar 2026), aktivitetId) }
                .doesNotThrowAnyException()
        }

        @Test
        fun `reise utenfor perioden avvises som brukerfeil`() {
            assertThatThrownBy { paraply.validerReise(Datoperiode(31 januar 2026, 28 februar 2026), aktivitetId) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Reisens periode må være innenfor perioden hvor bruker bor borte")
        }

        @Test
        fun `reise på annen aktivitet gir intern feil`() {
            assertThatThrownBy {
                paraply.validerReise(Datoperiode(1 februar 2026, 28 februar 2026), VilkårperiodeGlobalId.random())
            }.isInstanceOf(Feil::class.java)
                .hasMessageContaining("Reisen må høre til samme aktivitet som paraplyvilkåret")
        }
    }

    private fun fakta(
        antall: Int? = 6,
        begrunnelse: String? = "Begrunnelse",
    ) = FaktaMidlertidigBosted(
        fraAdresse = "Fra",
        tilAdresse = "Til",
        antallHjemreiserOrdinærKvote = antall,
        begrunnelseAntallHjemreiser = begrunnelse,
    )

    private fun paraply(
        fom: LocalDate = 1 februar 2026,
        tom: LocalDate = 28 februar 2026,
        aktivitetId: VilkårperiodeGlobalId = this.aktivitetId,
        resultat: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
        fakta: FaktaMidlertidigBosted = fakta(),
    ) = VilkårMidlertidigBosted(
        id = VilkårId.random(),
        globalId = VilkårGlobalId.random(),
        behandlingId = behandlingId,
        aktivitetId = aktivitetId,
        fom = fom,
        tom = tom,
        resultat = resultat,
        status = VilkårStatus.NY,
        delvilkårsett = emptyList(),
        fakta = fakta,
    )

    private fun reise(
        dato: LocalDate,
        aktivitetId: VilkårperiodeGlobalId = this.aktivitetId,
    ) = VilkårReise(
        behandlingId = behandlingId,
        aktivitetId = aktivitetId,
        reiseId = ReiseId.random(),
        fom = dato,
        tom = dato,
        resultat = Vilkårsresultat.OPPFYLT,
        status = VilkårStatus.NY,
        delvilkårsett = emptyList(),
        fakta = FaktaUbestemtType(typeReiseformål = TypeReiseformål.AVSLUTNING),
        parentVilkår = VilkårGlobalId.random(),
    )
}
