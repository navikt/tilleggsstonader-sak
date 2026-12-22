package no.nav.tilleggsstonader.sak.felles.domain

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType

/**
 * @param prioritet lavest er den som har høyest prioritet
 */
enum class FaktiskMålgruppe(
    private val prioritet: Int?,
    val gyldigeAktiviter: Set<AktivitetType>,
) {
    NEDSATT_ARBEIDSEVNE(
        prioritet = 1,
        gyldigeAktiviter = setOf(AktivitetType.TILTAK, AktivitetType.UTDANNING),
    ),
    ENSLIG_FORSØRGER(
        prioritet = 2,
        gyldigeAktiviter = setOf(AktivitetType.REELL_ARBEIDSSØKER, AktivitetType.UTDANNING),
    ),
    GJENLEVENDE(
        prioritet = 4,
        gyldigeAktiviter = setOf(AktivitetType.REELL_ARBEIDSSØKER, AktivitetType.UTDANNING),
    ),
    ARBEIDSSØKER(
        prioritet = 5,
        gyldigeAktiviter = setOf(AktivitetType.TILTAK),
    ),
    UNGDOMSPROGRAMMET(
        prioritet = 6,
        gyldigeAktiviter = setOf(AktivitetType.TILTAK),
    ),
    AKTIVITETSPENGER(
        prioritet = 3,
        gyldigeAktiviter = setOf(AktivitetType.TILTAK, AktivitetType.UTDANNING),
    ),
    ;

    fun prioritet() = prioritet ?: error("Målgruppe=${this.name} har ikke prioritet")

    @Suppress("REDUNDANT_ELSE_IN_WHEN")
    fun tilTypeAndel(stønadstype: Stønadstype): TypeAndel =
        when (stønadstype) {
            Stønadstype.BARNETILSYN -> {
                when (this) {
                    NEDSATT_ARBEIDSEVNE -> TypeAndel.TILSYN_BARN_AAP
                    AKTIVITETSPENGER -> TypeAndel.TILSYN_BARN_AKTIVITETSPENGER
                    ENSLIG_FORSØRGER -> TypeAndel.TILSYN_BARN_ENSLIG_FORSØRGER
                    GJENLEVENDE -> TypeAndel.TILSYN_BARN_ETTERLATTE
                    else -> error("Kan ikke opprette andel tilkjent ytelse for målgruppe $this")
                }
            }

            Stønadstype.LÆREMIDLER -> {
                when (this) {
                    NEDSATT_ARBEIDSEVNE -> TypeAndel.LÆREMIDLER_AAP
                    AKTIVITETSPENGER -> TypeAndel.LÆREMIDLER_AKTIVITETSPENGER
                    ENSLIG_FORSØRGER -> TypeAndel.LÆREMIDLER_ENSLIG_FORSØRGER
                    GJENLEVENDE -> TypeAndel.LÆREMIDLER_ETTERLATTE
                    else -> error("Kan ikke opprette andel tilkjent ytelse for målgruppe $this")
                }
            }

            Stønadstype.BOUTGIFTER -> {
                when (this) {
                    NEDSATT_ARBEIDSEVNE -> TypeAndel.BOUTGIFTER_AAP
                    AKTIVITETSPENGER -> TypeAndel.BOUTGIFTER_AKTIVITETSPENGER
                    ENSLIG_FORSØRGER -> TypeAndel.BOUTGIFTER_ENSLIG_FORSØRGER
                    GJENLEVENDE -> TypeAndel.BOUTGIFTER_ETTERLATTE
                    else -> error("Kan ikke opprette andel tilkjent ytelse for målgruppe $this")
                }
            }

            Stønadstype.DAGLIG_REISE_TSO -> {
                when (this) {
                    NEDSATT_ARBEIDSEVNE -> TypeAndel.DAGLIG_REISE_AAP
                    AKTIVITETSPENGER -> TypeAndel.DAGLIG_REISE_AKTIVITETSPENGER
                    ENSLIG_FORSØRGER -> TypeAndel.DAGLIG_REISE_ENSLIG_FORSØRGER
                    GJENLEVENDE -> TypeAndel.DAGLIG_REISE_ETTERLATTE
                    else -> error("Kan ikke opprette andel tilkjent ytelse for målgruppe $this")
                }
            }

            Stønadstype.REISE_TIL_SAMLING_TSO,
            -> {
                when (this) {
                    NEDSATT_ARBEIDSEVNE -> TypeAndel.REISE_TIL_SAMLING_AAP
                    AKTIVITETSPENGER -> TypeAndel.REISE_TIL_SAMLING_AKTIVITETSPENGER
                    ENSLIG_FORSØRGER -> TypeAndel.REISE_TIL_SAMLING_ENSLIG_FORSØRGER
                    GJENLEVENDE -> TypeAndel.REISE_TIL_SAMLING_ETTERLATTE
                    else -> error("Kan ikke opprette andel tilkjent ytelse for målgruppe $this")
                }
            }

            Stønadstype.REISE_TIL_SAMLING_TSR,
            Stønadstype.DAGLIG_REISE_TSR,
            Stønadstype.FLYTTING_TSR,
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
            Stønadstype.REISE_ARBEID,
            -> error("Kan ikke utlede Typeandel for $stønadstype fra FaktiskMålgruppe")

            Stønadstype.FLYTTING_TSO,
            -> {
                when (this) {
                    NEDSATT_ARBEIDSEVNE -> TypeAndel.FLYTTING_AAP
                    ENSLIG_FORSØRGER -> TypeAndel.FLYTTING_ENSLIG_FORSØRGER
                    GJENLEVENDE -> TypeAndel.FLYTTING_ETTERLATTE
                    AKTIVITETSPENGER -> TypeAndel.FLYTTING_AKTIVITETSPENGER
                    else -> error("Kan ikke opprette andel tilkjent ytelse for målgruppe $this")
                }
            }

            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO -> {
                when (this) {
                    NEDSATT_ARBEIDSEVNE -> TypeAndel.REISE_OPPSTART_AAP
                    AKTIVITETSPENGER -> TypeAndel.REISE_OPPSTART_AKTIVITETSPENGER
                    ENSLIG_FORSØRGER -> TypeAndel.REISE_OPPSTART_ENSLIG_FORSØRGER
                    GJENLEVENDE -> TypeAndel.REISE_OPPSTART_ETTERLATTE
                    else -> error("Kan ikke opprette andel tilkjent ytelse for målgruppe $this")
                }
            }
        }
}
