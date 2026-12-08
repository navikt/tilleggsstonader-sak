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
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagreVilkårROAHReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.tilVilkårType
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
    fun `ny paraplyperiode som fortsatt inneholder reisene er gyldig`() {
        val reise = reiseVilkår(15 februar 2026)

        assertThatCode {
            ROAHVilkårValideringUtil.validerReiserMotEndretParaply(
                midlertidigBosted("Fra", "Til", fom = 1 februar 2026, tom = 15 februar 2026),
                listOf(reise),
            )
        }.doesNotThrowAnyException()
    }

    @Test
    fun `ny paraplyperiode som utelater en reise gir varsel`() {
        val reiseInnenfor = reiseVilkår(10 februar 2026)
        val reiseUtenfor = reiseVilkår(20 februar 2026)

        assertThatThrownBy {
            ROAHVilkårValideringUtil.validerReiserMotEndretParaply(
                midlertidigBosted("Fra", "Til", fom = 1 februar 2026, tom = 15 februar 2026),
                listOf(reiseInnenfor, reiseUtenfor),
            )
        }.isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("1 reise(r) ville havnet utenfor")
    }

    @Test
    fun `paraplyvilkår som overlapper et annet på samme aktivitet avvises`() {
        val eksisterende = paraply(fom = 1 februar 2026, tom = 15 februar 2026)

        assertThatThrownBy {
            ROAHVilkårValideringUtil.validerIkkeOverlappendeParaplyvilkår(
                midlertidigBosted("Fra", "Til", fom = 15 februar 2026, tom = 28 februar 2026),
                eksisterendeVilkår = null,
                vilkårIBehandling = listOf(eksisterende),
            )
        }.isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("overlapper med en annen periode hvor bruker bor borte")
    }

    @Test
    fun `paraplyvilkår som grenser til, er på annen aktivitet, er slettet eller er seg selv, er gyldig`() {
        val eksisterende = paraply(fom = 1 februar 2026, tom = 15 februar 2026)
        val annenAktivitet = paraply(fom = 1 februar 2026, tom = 28 februar 2026, aktivitetId = VilkårperiodeGlobalId.random())
        val slettet =
            paraply(
                fom = 1 februar 2026,
                tom = 28 februar 2026,
            ).copy(status = VilkårStatus.SLETTET, resultat = Vilkårsresultat.SLETTET, slettetKommentar = "slettet")

        fun valider(
            nytt: LagreVilkårMidlertidigBosted,
            eksisterendeVilkår: Vilkår? = null,
            vilkår: List<Vilkår>,
        ) = ROAHVilkårValideringUtil.validerIkkeOverlappendeParaplyvilkår(nytt, eksisterendeVilkår, vilkår)

        assertThatCode {
            valider(midlertidigBosted("Fra", "Til", fom = 16 februar 2026, tom = 28 februar 2026), vilkår = listOf(eksisterende))
            valider(midlertidigBosted("Fra", "Til"), vilkår = listOf(annenAktivitet, slettet))
            valider(midlertidigBosted("Fra", "Til", fom = 10 februar 2026, tom = 20 februar 2026), eksisterende, listOf(eksisterende))
        }.doesNotThrowAnyException()
    }

    @Test
    fun `paraply kan ikke flyttes til annen aktivitet når den har reiser`() {
        val reise = reiseVilkår(10 februar 2026)

        assertThatThrownBy {
            ROAHVilkårValideringUtil.validerReiserMotEndretParaply(
                midlertidigBosted("Fra", "Til", aktivitetId = VilkårperiodeGlobalId.random()),
                listOf(reise),
            )
        }.isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("Aktiviteten kan ikke endres")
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

    @Test
    fun `oppfylt paraplyvilkår krever antall hjemreiser`() {
        assertThatThrownBy {
            ROAHVilkårValideringUtil.validerAntallHjemreiser(
                faktaMidlertidigBosted(antall = null),
                Vilkårsresultat.OPPFYLT,
            )
        }.isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("Antall hjemreiser innenfor ordinær kvote må fylles ut")
    }

    @Test
    fun `oppfylt paraplyvilkår krever begrunnelse for antall hjemreiser`() {
        assertThatThrownBy {
            ROAHVilkårValideringUtil.validerAntallHjemreiser(
                faktaMidlertidigBosted(begrunnelse = " "),
                Vilkårsresultat.OPPFYLT,
            )
        }.isInstanceOf(ApiFeil::class.java)
            .hasMessageContaining("Begrunnelse for antall hjemreiser må fylles ut")
    }

    @Test
    fun `oppfylt paraplyvilkår med antall hjemreiser og begrunnelse er gyldig`() {
        assertThatCode {
            ROAHVilkårValideringUtil.validerAntallHjemreiser(faktaMidlertidigBosted(), Vilkårsresultat.OPPFYLT)
        }.doesNotThrowAnyException()
    }

    @Test
    fun `ikke oppfylt paraplyvilkår krever ikke antall hjemreiser`() {
        assertThatCode {
            ROAHVilkårValideringUtil.validerAntallHjemreiser(
                faktaMidlertidigBosted(antall = null, begrunnelse = null),
                Vilkårsresultat.IKKE_OPPFYLT,
            )
        }.doesNotThrowAnyException()
    }

    private fun faktaMidlertidigBosted(
        antall: Int? = 6,
        begrunnelse: String? = "Begrunnelse",
    ) = FaktaMidlertidigBosted(
        fraAdresse = "Fra",
        tilAdresse = "Til",
        antallHjemreiserOrdinærKvote = antall,
        begrunnelseAntallHjemreiser = begrunnelse,
    )

    @Test
    fun `reiser med ulikt formål som overlapper avvises, også på én felles dag`() {
        val hjemreise = reiseVilkår(fom = 1 januar 2026, tom = 5 januar 2026, typeReiseformål = TypeReiseformål.HJEMREISE)
        val oppstart = reiseVilkår(fom = 10 januar 2026, typeReiseformål = TypeReiseformål.OPPSTART)

        assertThatThrownBy {
            validerReiser(reise(1 januar 2026, 1 januar 2026, TypeReiseformål.OPPSTART), listOf(hjemreise))
        }.isInstanceOf(ApiFeil::class.java).hasMessageContaining("Reisen overlapper i tid med en annen reise")
        assertThatThrownBy {
            validerReiser(reise(10 januar 2026, 10 januar 2026, TypeReiseformål.AVSLUTNING), listOf(oppstart))
        }.isInstanceOf(ApiFeil::class.java)
    }

    @Test
    fun `reiser med samme formål som overlapper delvis avvises`() {
        val hjemreise = reiseVilkår(fom = 1 januar 2026, tom = 5 januar 2026, typeReiseformål = TypeReiseformål.HJEMREISE)

        assertThatThrownBy {
            validerReiser(reise(3 januar 2026, 8 januar 2026, TypeReiseformål.HJEMREISE), listOf(hjemreise))
        }.isInstanceOf(ApiFeil::class.java)
    }

    @Test
    fun `reiser med samme formål og lik periode, som ikke overlapper, er slettet eller er seg selv, er gyldig`() {
        val hjemreise = reiseVilkår(fom = 1 januar 2026, tom = 5 januar 2026, typeReiseformål = TypeReiseformål.HJEMREISE)
        val slettet =
            reiseVilkår(fom = 1 januar 2026, typeReiseformål = TypeReiseformål.OPPSTART)
                .copy(status = VilkårStatus.SLETTET, resultat = Vilkårsresultat.SLETTET, slettetKommentar = "slettet")
        val paraply = paraply(fom = 1 januar 2026, tom = 31 januar 2026)

        assertThatCode {
            validerReiser(reise(1 januar 2026, 5 januar 2026, TypeReiseformål.HJEMREISE), listOf(hjemreise, paraply))
            validerReiser(reise(6 januar 2026, 6 januar 2026, TypeReiseformål.AVSLUTNING), listOf(hjemreise))
            validerReiser(reise(1 januar 2026, 1 januar 2026, TypeReiseformål.AVSLUTNING), listOf(slettet))
            validerReiser(
                reise(2 januar 2026, 2 januar 2026, TypeReiseformål.OPPSTART),
                listOf(hjemreise),
                eksisterendeVilkår = hjemreise,
            )
        }.doesNotThrowAnyException()
    }

    private fun validerReiser(
        nyReise: LagreVilkårROAHReise,
        vilkårIBehandling: List<Vilkår>,
        eksisterendeVilkår: Vilkår? = null,
    ) = ROAHVilkårValideringUtil.validerIkkeOverlappendeReiser(nyReise, eksisterendeVilkår, vilkårIBehandling)

    private fun reiseVilkår(
        fom: LocalDate,
        tom: LocalDate = fom,
        typeReiseformål: TypeReiseformål = TypeReiseformål.AVSLUTNING,
    ): Vilkår =
        vilkår(
            type = typeReiseformål.tilVilkårType(),
            parentVilkår = VilkårGlobalId.random(),
            fom = fom,
            tom = tom,
            fakta =
                FaktaROAHUbestemt(
                    reiseId = ReiseId.random(),
                    aktivitetId = aktivitetId,
                    typeReiseformål = typeReiseformål,
                ),
        )

    private fun midlertidigBosted(
        fraAdresse: String,
        tilAdresse: String,
        fom: LocalDate = 1 februar 2026,
        tom: LocalDate = 28 februar 2026,
        aktivitetId: VilkårperiodeGlobalId = this.aktivitetId,
    ) = LagreVilkårMidlertidigBosted(
        fom = fom,
        tom = tom,
        aktivitetId = aktivitetId,
        svar = emptyMap(),
        fakta =
            FaktaMidlertidigBosted(
                fraAdresse = fraAdresse,
                tilAdresse = tilAdresse,
            ),
    )

    private fun valider(
        reise: LagreVilkårROAHReise,
        paraply: Vilkår?,
    ) = ROAHVilkårValideringUtil.validerTilhørendeParaplyvilkår(reise, paraply, vilkårId = null)

    private fun reise(
        fom: LocalDate,
        tom: LocalDate,
        typeReiseformål: TypeReiseformål = TypeReiseformål.AVSLUTNING,
    ) = LagreVilkårROAHReise(
        fom = fom,
        tom = tom,
        reiseId = ReiseId.random(),
        aktivitetId = aktivitetId,
        svar = emptyMap(),
        fakta = FaktaUbestemtType(typeReiseformål = typeReiseformål),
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
            fakta = FaktaROAHMidlertidigBosted(aktivitetId, "Fra", "Til"),
        )
}
