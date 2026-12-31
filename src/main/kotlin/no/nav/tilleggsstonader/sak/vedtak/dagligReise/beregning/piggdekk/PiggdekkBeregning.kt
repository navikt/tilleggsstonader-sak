package no.nav.tilleggsstonader.sak.vedtak.dagligReise.beregning.piggdekk

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.brukerfeil
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.sak.util.datoEllerNesteMandagHvisLørdagEllerSøndag
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatForPiggdekkavgift
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.BeregningsresultatPiggdekk
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.RammevedtakPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.VilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.VilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Hele det registrerte beløpet for piggdekkavgift utbetales én gang per oppfylte vilkår,
 * uansett om det gjelder dags-, måneds- eller sesongoblat.
 *
 * Beløpet utbetales så snart som mulig, altså første ukedag fra og med [dagensDato].
 * Et uendret beløp fra forrige vedtak beholder sin utbetalingsdato, slik at det ikke utbetales på nytt.
 */
object PiggdekkBeregning {
    fun beregn(
        piggdekkvilkår: List<VilkårDagligReisePiggdekk>,
        oppfylteVilkårDagligReise: List<VilkårDagligReise>,
        rammevedtakPrivatBil: RammevedtakPrivatBil?,
        forrigeBeregningsresultat: BeregningsresultatPiggdekk?,
        stønadstype: Stønadstype,
        brukersNavKontor: String?,
        dagensDato: LocalDate,
    ): BeregningsresultatPiggdekk? {
        val oppfyltePiggdekkvilkår = piggdekkvilkår.filter { it.resultat == Vilkårsresultat.OPPFYLT }
        if (oppfyltePiggdekkvilkår.isEmpty()) return null

        val forrigeResultatPerVilkår = forrigeBeregningsresultat?.piggdekkavgifter.orEmpty().associateBy { it.vilkårGlobalId }

        val piggdekkavgifter =
            oppfyltePiggdekkvilkår
                .map { vilkår ->
                    beregnForVilkår(
                        vilkår = vilkår,
                        oppfylteVilkårDagligReise = oppfylteVilkårDagligReise,
                        rammevedtakPrivatBil = rammevedtakPrivatBil,
                        forrigeResultatPerVilkår = forrigeResultatPerVilkår,
                        stønadstype = stønadstype,
                        brukersNavKontor = brukersNavKontor,
                        dagensDato = dagensDato,
                    )
                }.sortedWith(compareBy({ it.utbetalingsdato }, { it.fom }))

        return BeregningsresultatPiggdekk(piggdekkavgifter = piggdekkavgifter)
    }

    private fun beregnForVilkår(
        vilkår: VilkårDagligReisePiggdekk,
        oppfylteVilkårDagligReise: List<VilkårDagligReise>,
        rammevedtakPrivatBil: RammevedtakPrivatBil?,
        forrigeResultatPerVilkår: Map<VilkårGlobalId, BeregningsresultatForPiggdekkavgift>,
        stønadstype: Stønadstype,
        brukersNavKontor: String?,
        dagensDato: LocalDate,
    ): BeregningsresultatForPiggdekkavgift {
        val vilkårGlobalId = vilkår.globalId ?: feil("Piggdekkvilkår ${vilkår.id} mangler globalId")
        val fakta = vilkår.fakta ?: feil("Oppfylt piggdekkvilkår ${vilkår.id} mangler fakta")
        val beløp = fakta.beløp.tilHeleKroner()

        val privatBilVilkår =
            oppfylteVilkårDagligReise.singleOrNull {
                it.globalId == vilkår.privatBilVilkårGlobalId && it.fakta is FaktaPrivatBil
            } ?: brukerfeil("Piggdekkavgift er knyttet til en reise med privat bil som ikke er oppfylt")
        val reiseId = privatBilVilkår.fakta.reiseId

        val forrigeResultat = forrigeResultatPerVilkår[vilkårGlobalId]
        if (forrigeResultat != null && forrigeResultat.beløp == beløp && forrigeResultat.reiseId == reiseId) {
            return forrigeResultat.copy(
                fom = vilkår.fom,
                tom = vilkår.tom,
                typeOblat = fakta.typeOblat,
                fraTidligereVedtak = true,
            )
        }

        val rammevedtakForReise =
            rammevedtakPrivatBil?.reiser?.singleOrNull { it.reiseId == reiseId }
                ?: brukerfeil("Kan ikke innvilge piggdekkavgift for en reise med privat bil som ikke er innvilget")

        val målgrupper =
            rammevedtakForReise.grunnlag.vedtaksperioder
                .filter { it.overlapper(vilkår) }
                .map { it.målgruppe }
                .distinct()
        brukerfeilHvis(målgrupper.isEmpty()) {
            "Perioden for piggdekkavgift må overlappe med en vedtaksperiode"
        }
        brukerfeilHvis(målgrupper.size > 1) {
            "Vi støtter foreløpig ikke ulike målgrupper i perioden for piggdekkavgift. Ta kontakt med utviklerteamet hvis du trenger dette."
        }

        return BeregningsresultatForPiggdekkavgift(
            vilkårGlobalId = vilkårGlobalId,
            reiseId = reiseId,
            fom = vilkår.fom,
            tom = vilkår.tom,
            typeOblat = fakta.typeOblat,
            beløp = beløp,
            utbetalingsdato = dagensDato.datoEllerNesteMandagHvisLørdagEllerSøndag(),
            målgruppe = målgrupper.single(),
            tiltaksvariant = if (stønadstype == Stønadstype.DAGLIG_REISE_TSR) rammevedtakForReise.tiltaksvariant else null,
            brukersNavKontor = brukersNavKontor,
            fraTidligereVedtak = false,
        )
    }

    private fun BigDecimal.tilHeleKroner(): Int =
        try {
            intValueExact()
        } catch (e: ArithmeticException) {
            brukerfeil("Beløp for piggdekkavgift må være et helt antall kroner")
        }
}
