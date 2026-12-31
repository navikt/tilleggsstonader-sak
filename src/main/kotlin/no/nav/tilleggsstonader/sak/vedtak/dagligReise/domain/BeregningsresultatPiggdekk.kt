package no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Periode
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import java.time.LocalDate

/**
 * Piggdekkavgift utbetales som ett engangsbeløp per oppfylte piggdekkvilkår, uavhengig av type oblat.
 */
data class BeregningsresultatPiggdekk(
    val piggdekkavgifter: List<BeregningsresultatForPiggdekkavgift>,
)

/**
 * @param fom og [tom] er perioden til piggdekkvilkåret, og påvirker ikke beløpet
 * @param utbetalingsdato første ukedag beløpet kan utbetales. Videreføres fra forrige vedtak så lenge beløpet er uendret,
 * slik at samme avgift ikke utbetales på nytt ved revurdering.
 */
data class BeregningsresultatForPiggdekkavgift(
    val vilkårGlobalId: VilkårGlobalId,
    val reiseId: ReiseId,
    override val fom: LocalDate,
    override val tom: LocalDate,
    val typeOblat: TypeOblat,
    val beløp: Int,
    val utbetalingsdato: LocalDate,
    val målgruppe: FaktiskMålgruppe,
    val tiltaksvariant: TypeAktivitet?,
    val brukersNavKontor: String?,
    val fraTidligereVedtak: Boolean,
) : Periode<LocalDate> {
    init {
        validatePeriode()
    }
}
