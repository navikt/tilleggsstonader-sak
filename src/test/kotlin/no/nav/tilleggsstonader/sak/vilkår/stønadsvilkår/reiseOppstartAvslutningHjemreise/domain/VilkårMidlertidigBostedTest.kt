package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain

import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.feil.Feil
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
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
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
            assertThatThrownBy { paraply().valider(aktivitet = null, paraplyvilkårIBehandlingen = emptyList(), eksisterende = null) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Aktiviteten finnes ikke")
        }

        @ParameterizedTest
        @EnumSource(value = VilkårStatus::class, names = ["NY", "SLETTET"])
        fun `aktiviteten kan ikke endres, uansett om paraplyvilkåret har reiser`(statusPåReise: VilkårStatus) {
            val utenReiser = paraply()
            val medReise = paraply(reiser = listOf(reise(10 februar 2026, status = statusPåReise)))
            val annenAktivitet = VilkårperiodeGlobalId.random()

            listOf(utenReiser, medReise).forEach { eksisterende ->
                assertThatThrownBy {
                    eksisterende
                        .copy(aktivitetId = annenAktivitet)
                        .valider(aktivitet = aktivitet, paraplyvilkårIBehandlingen = emptyList(), eksisterende = eksisterende)
                }.isInstanceOf(Feil::class.java)
                    .hasMessageContaining("Kan ikke endre aktiviteten til et paraplyvilkår")
            }
        }

        @Test
        fun `endring uten ny aktivitet er gyldig`() {
            val eksisterende = paraply(reiser = listOf(reise(10 februar 2026)))

            assertThatCode {
                eksisterende
                    .copy(tom = 27 februar 2026)
                    .valider(aktivitet = aktivitet, paraplyvilkårIBehandlingen = listOf(eksisterende), eksisterende = eksisterende)
            }.doesNotThrowAnyException()
        }
    }

    @Nested
    inner class Overlapp {
        @Test
        fun `paraplyvilkår som overlapper et annet på samme aktivitet avvises`() {
            val eksisterende = paraply(fom = 1 februar 2026, tom = 15 februar 2026)

            assertThatThrownBy {
                paraply(
                    fom = 15 februar 2026,
                    tom = 28 februar 2026,
                ).valider(aktivitet = aktivitet, paraplyvilkårIBehandlingen = listOf(eksisterende), eksisterende = null)
            }.isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("overlapper med en annen periode hvor bruker bor borte")
        }
    }

    @Nested
    inner class ReiserIPerioden {
        @Test
        fun `periode som inneholder reisene er gyldig, også på grensene`() {
            assertThatCode {
                paraply(fom = 1 februar 2026, tom = 15 februar 2026, reiser = listOf(reise(1 februar 2026), reise(15 februar 2026)))
            }.doesNotThrowAnyException()
        }

        @Test
        fun `periode som utelater en reise avvises`() {
            val paraply =
                paraply(fom = 1 februar 2026, tom = 28 februar 2026, reiser = listOf(reise(10 februar 2026), reise(20 februar 2026)))

            assertThatThrownBy { paraply.copy(tom = 15 februar 2026) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Alle reiser må være innenfor perioden hvor bruker bor borte. Endre perioden eller reisen.")
        }
    }

    @Nested
    inner class MedReise {
        private val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)

        @Test
        fun `ny reise innenfor perioden legges til, også på grensene`() {
            val første = reise(1 februar 2026)
            val siste = reise(28 februar 2026)

            val oppdatert = paraply.medReise(første).medReise(siste)

            assertThat(oppdatert.reiser).containsExactly(første, siste)
        }

        @Test
        fun `eksisterende reise erstattes`() {
            val reise = reise(10 februar 2026)
            val endret = reise(12 februar 2026, id = reise.id)

            val oppdatert = paraply.medReise(reise).medReise(endret)

            assertThat(oppdatert.reiser).containsExactly(endret)
        }

        @Test
        fun `reise utenfor perioden avvises som brukerfeil`() {
            assertThatThrownBy { paraply.medReise(reise(31 januar 2026)) }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("Alle reiser må være innenfor perioden hvor bruker bor borte. Endre perioden eller reisen.")
        }

        @Test
        fun `slettet paraplyvilkår kan ikke få reiser`() {
            val slettet = paraply.copy(status = VilkårStatus.SLETTET, resultat = Vilkårsresultat.SLETTET)

            assertThatThrownBy { slettet.medReise(reise(10 februar 2026)) }
                .isInstanceOf(Feil::class.java)
                .hasMessageContaining("Paraplyvilkåret er slettet")
        }
    }

    @Nested
    inner class KanSlettes {
        @Test
        fun `paraplyvilkår med reiser kan ikke slettes`() {
            assertThatThrownBy { paraply(reiser = listOf(reise(10 februar 2026))).validerKanSlettes() }
                .isInstanceOf(ApiFeil::class.java)
                .hasMessageContaining("har reiser knyttet til seg og kan ikke slettes")
        }
    }

    @Nested
    inner class Spørringer {
        @Test
        fun `overlapperMed gjelder bare andre paraplyvilkår på samme aktivitet som ikke er slettet`() {
            val paraply = paraply(fom = 1 februar 2026, tom = 15 februar 2026)

            assertThat(paraply.overlapperMed(paraply(fom = 15 februar 2026, tom = 28 februar 2026))).isTrue()
            assertThat(paraply.overlapperMed(paraply(fom = 16 februar 2026, tom = 28 februar 2026))).isFalse()
            assertThat(paraply.overlapperMed(paraply(aktivitetId = VilkårperiodeGlobalId.random()))).isFalse()
            assertThat(paraply.overlapperMed(paraply().copy(status = VilkårStatus.SLETTET))).isFalse()
            assertThat(paraply.overlapperMed(paraply)).isFalse()
        }

        @Test
        fun `harAktiveReiser ser bort fra slettede reiser`() {
            assertThat(paraply().harAktiveReiser()).isFalse()
            assertThat(paraply(reiser = listOf(reise(10 februar 2026, status = VilkårStatus.SLETTET))).harAktiveReiser()).isFalse()
            assertThat(paraply(reiser = listOf(reise(10 februar 2026))).harAktiveReiser()).isTrue()
        }

        @Test
        fun `alleReiserErInnenforPerioden ser bort fra slettede reiser`() {
            val paraply =
                paraply(
                    fom = 1 februar 2026,
                    tom = 15 februar 2026,
                    reiser = listOf(reise(1 februar 2026), reise(20 februar 2026, status = VilkårStatus.SLETTET)),
                )

            assertThat(paraply.alleReiserErInnenforPerioden()).isTrue()
        }
    }

    @Nested
    inner class Resultat {
        @Test
        fun `reise under oppfylt paraplyvilkår beholder sitt eget resultat`() {
            val oppfylt = reise(10 februar 2026)
            val ikkeOppfylt = reise(11 februar 2026, resultat = Vilkårsresultat.IKKE_OPPFYLT)
            val paraply = paraply(reiser = listOf(oppfylt, ikkeOppfylt))

            assertThat(paraply.reiser.single { it.id == oppfylt.id }.resultat).isEqualTo(Vilkårsresultat.OPPFYLT)
            assertThat(paraply.reiser.single { it.id == ikkeOppfylt.id }.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
            assertThat(paraply.oppfylteReiser()).containsExactly(oppfylt)
        }

        @Test
        fun `slettet reise beholder resultatet sitt når paraplyvilkåret ikke er oppfylt`() {
            val slettet = reise(10 februar 2026, resultat = Vilkårsresultat.SLETTET, status = VilkårStatus.SLETTET)
            val paraply =
                paraply(resultat = Vilkårsresultat.IKKE_OPPFYLT, fakta = fakta(antall = null, begrunnelse = null), reiser = listOf(slettet))

            assertThat(paraply.reiser.single { it.id == slettet.id }.resultat).isEqualTo(Vilkårsresultat.SLETTET)
            assertThat(paraply.oppfylteReiser()).isEmpty()
        }

        @Test
        fun `oppdatert paraplyvilkår tar over reisene med sitt eget resultat`() {
            val reise = reise(10 februar 2026)
            val eksisterende = paraply(reiser = listOf(reise))
            val oppdatert = paraply(resultat = Vilkårsresultat.IKKE_OPPFYLT, fakta = fakta(antall = null, begrunnelse = null))

            val medReiser = oppdatert.medReiserFra(eksisterende)

            assertThat(medReiser.reiser.single().id).isEqualTo(reise.id)
            assertThat(medReiser.reiser.single().resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        }

        @Test
        fun `reise som ikke har fått resultatet sitt fra paraplyvilkåret gir feil`() {
            val paraply = paraply(reiser = listOf(reise(10 februar 2026)))

            assertThatThrownBy { paraply.copy(resultat = Vilkårsresultat.IKKE_OPPFYLT, fakta = fakta(antall = null, begrunnelse = null)) }
                .isInstanceOf(Feil::class.java)
                .hasMessageContaining("Reisene har ikke fått resultatet sitt fra paraplyvilkåret")
        }

        @ParameterizedTest
        @EnumSource(value = Vilkårsresultat::class, names = ["OPPFYLT"], mode = EnumSource.Mode.EXCLUDE)
        fun `reise er ikke oppfylt når paraplyvilkåret ikke er oppfylt`(paraplyvilkåretsResultat: Vilkårsresultat) {
            val reise = reise(10 februar 2026)
            val paraply = paraply(resultat = paraplyvilkåretsResultat, reiser = listOf(reise))

            assertThat(paraply.reiser.single { it.id == reise.id }.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
            assertThat(paraply.oppfylteReiser()).isEmpty()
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
        reiser: List<VilkårReise> = emptyList(),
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
        reiser = reiser.map { it.medParaplyvilkåretsResultat(paraplyvilkåretsResultat = resultat) },
    )

    private fun reise(
        dato: LocalDate,
        resultat: Vilkårsresultat = Vilkårsresultat.OPPFYLT,
        status: VilkårStatus = VilkårStatus.NY,
        id: VilkårId = VilkårId.random(),
    ) = VilkårReise(
        id = id,
        reiseId = ReiseId.random(),
        fom = dato,
        tom = dato,
        egenVurdering = resultat,
        paraplyvilkåretsResultat = Vilkårsresultat.OPPFYLT,
        status = status,
        delvilkårsett = emptyList(),
        fakta = FaktaUbestemtType(typeReiseformål = TypeReiseformål.AVSLUTNING),
    )
}
