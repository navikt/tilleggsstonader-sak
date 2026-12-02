package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAHReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ROAHVilkårValideringUtilTest {
    private val aktivitetId = VilkårperiodeGlobalId.random()

    @Test
    fun `reise innenfor paraplyens periode er gyldig, også på grensene`() {
        val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)

        assertThatCode { valider(reise(1 februar 2026, 28 februar 2026), paraply) }.doesNotThrowAnyException()
    }

    @Test
    fun `reise som starter før paraplyen avvises som brukerfeil`() {
        val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)

        assertThatThrownBy { valider(reise(31 januar 2026, 28 februar 2026), paraply) }
            .isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("Reisens periode må være innenfor perioden hvor bruker bor borte")
    }

    @Test
    fun `reise som slutter etter paraplyen avvises som brukerfeil`() {
        val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)

        assertThatThrownBy { valider(reise(1 februar 2026, 1 mars 2026), paraply) }
            .isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("Reisens periode må være innenfor perioden hvor bruker bor borte")
    }

    @Test
    fun `paraply uten periode gir intern feil`() {
        val paraply = paraply(fom = null, tom = null)

        assertThatThrownBy { valider(reise(1 februar 2026, 28 februar 2026), paraply) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("Forventer at fom er satt")
    }

    @Test
    fun `paraply på annen aktivitet gir intern feil`() {
        val paraply = paraply(fom = 1 januar 2026, tom = 31 mars 2026, aktivitetId = VilkårperiodeGlobalId.random())

        assertThatThrownBy { valider(reise(1 februar 2026, 28 februar 2026), paraply) }
            .isInstanceOf(Feil::class.java)
            .hasMessageContaining("Reisen må høre til samme aktivitet som paraplyvilkåret")
    }

    @Test
    fun `paraplyvilkår med reiser knyttet til seg kan ikke slettes`() {
        val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)
        val reise = reiseVilkår(10 februar 2026).copy(parentVilkår = paraply.globalId)

        assertThatThrownBy {
            ROAHVilkårValideringUtil.validerKanSlettes(paraply, listOf(paraply, reise))
        }.isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("har reiser knyttet til seg og kan ikke slettes")
    }

    @Test
    fun `paraplyvilkår kan slettes hvis reisene er slettet eller ikke finnes`() {
        val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)
        val slettetReise =
            reiseVilkår(10 februar 2026).copy(
                parentVilkår = paraply.globalId,
                status = VilkårStatus.SLETTET,
                slettetKommentar = "kommentar",
            )

        assertThatCode {
            ROAHVilkårValideringUtil.validerKanSlettes(paraply, listOf(paraply))
            ROAHVilkårValideringUtil.validerKanSlettes(paraply, listOf(paraply, slettetReise))
        }.doesNotThrowAnyException()
    }

    @Test
    fun `vilkår som ikke er ROAH-vilkår kan ikke slettes`() {
        val annetVilkår = vilkår(type = VilkårType.DAGLIG_REISE)

        assertThatThrownBy {
            ROAHVilkårValideringUtil.validerKanSlettes(annetVilkår, listOf(annetVilkår))
        }.isInstanceOf(Feil::class.java)
            .hasMessageContaining("ikke et vilkår for reise oppstart, avslutning og hjemreise")
    }

    @Test
    fun `reise kan slettes selv om den har parent`() {
        val paraply = paraply(fom = 1 februar 2026, tom = 28 februar 2026)
        val reise = reiseVilkår(10 februar 2026).copy(parentVilkår = paraply.globalId)

        assertThatCode {
            ROAHVilkårValideringUtil.validerKanSlettes(reise, listOf(paraply, reise))
        }.doesNotThrowAnyException()
    }

    private fun reiseVilkår(dato: LocalDate): Vilkår =
        vilkår(
            type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
            parentVilkår = VilkårGlobalId.random(),
            fom = dato,
            tom = dato,
            fakta =
                FaktaROAHUbestemt(
                    reiseId = ReiseId.random(),
                    aktivitetId = aktivitetId,
                    typeReiseformål = TypeReiseformål.AVSLUTNING,
                ),
        )

    private fun valider(
        reise: LagreVilkårROAHReise,
        paraply: Vilkår?,
    ) = ROAHVilkårValideringUtil.validerTilhørendeParaplyvilkår(reise, paraply, vilkårId = null)

    private fun reise(
        fom: LocalDate,
        tom: LocalDate,
    ) = LagreVilkårROAHReise(
        fom = fom,
        tom = tom,
        reiseId = ReiseId.random(),
        aktivitetId = aktivitetId,
        svar = emptyMap(),
        fakta = FaktaUbestemtType(typeReiseformål = TypeReiseformål.AVSLUTNING),
        parentVilkår = VilkårGlobalId.random(),
    )

    private fun paraply(
        fom: LocalDate?,
        tom: LocalDate?,
        aktivitetId: VilkårperiodeGlobalId = this.aktivitetId,
    ): Vilkår =
        vilkår(
            type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
            fom = fom,
            tom = tom,
            fakta =
                FaktaROAHMidlertidigBosted(
                    aktivitetId = aktivitetId,
                    fraAdresse = "Fra",
                    tilAdresse = "Til",
                    antallHjemreiserOrdinærKvote = 6,
                    begrunnelseAntallHjemreiser = "Begrunnelse",
                ),
        )
}
