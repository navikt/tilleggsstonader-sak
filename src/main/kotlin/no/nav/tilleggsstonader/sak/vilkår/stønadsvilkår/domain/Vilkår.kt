package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Sporbar
import no.nav.tilleggsstonader.sak.util.erFørsteDagIMåneden
import no.nav.tilleggsstonader.sak.util.erSisteDagIMåneden
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import org.springframework.data.annotation.Id
import org.springframework.data.relational.core.mapping.Column
import org.springframework.data.relational.core.mapping.Embedded
import org.springframework.data.relational.core.mapping.Table
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * En vilkårsvurdering per type [VilkårType].
 * For noen typer så er det per [VilkårType] og [barnId], hvor man må vurdere vilkåret per barn til søkeren
 *
 * Hver vilkårsvurdering har delvilkår. Hvert delvilkår har vurderinger med svar, og kanskje begrunnelse.
 *
 * Husk at [opphavsvilkår] må tas stilling til når man kopierer denne
 */
@Table("vilkar")
data class Vilkår(
    @Id
    val id: VilkårId = VilkårId.random(),
    val globalId: VilkårGlobalId?,
    val behandlingId: BehandlingId,
    val resultat: Vilkårsresultat = Vilkårsresultat.IKKE_TATT_STILLING_TIL,
    val status: VilkårStatus?,
    val type: VilkårType,
    val fom: LocalDate? = null,
    val tom: LocalDate? = null,
    val utgift: Int? = null,
    val barnId: BarnId? = null,
    val erFremtidigUtgift: Boolean,
    @Embedded(onEmpty = Embedded.OnEmpty.USE_EMPTY)
    val sporbar: Sporbar = Sporbar(),
    @Column("delvilkar")
    val delvilkårwrapper: DelvilkårWrapper,
    @Embedded(onEmpty = Embedded.OnEmpty.USE_NULL, prefix = "opphavsvilkaar_")
    val opphavsvilkår: Opphavsvilkår?,
    val gitVersjon: String?,
    val slettetKommentar: String? = null,
    val fakta: VilkårFakta? = null,
    @Column("parent_vilkar")
    val parentVilkår: VilkårGlobalId?,
) {
    val delvilkårsett get() = delvilkårwrapper.delvilkårsett

    init {
        require(resultat.erIkkeDelvilkårsresultat()) // Verdien AUTOMATISK_OPPFYLT er kun forbeholdt delvilkår
        if (fom != null || tom != null) {
            require(fom != null) { "Krever at fom er satt hvis tom er satt" }
            require(tom != null) { "Krever at tom er satt hvis fom er satt" }
            require(fom <= tom) { "Krever at fom <= tom" }
            require(utgift == null || utgift >= 0) { "Utgift må være positivt tall" }

            validerDataForType(fom, tom)
            validerSlettefelter()
        }
    }

    private fun validerSlettefelter() {
        if (status == VilkårStatus.SLETTET) {
            feilHvis(slettetKommentar.isNullOrBlank()) {
                "Mangler kommentar for resultat=$resultat"
            }
        } else {
            feilHvis(!slettetKommentar.isNullOrBlank()) {
                "Kan ikke ha slettetkommentar med resultat=$resultat"
            }
        }
    }

    private fun validerDataForType(
        fom: LocalDate,
        tom: LocalDate,
    ) {
        when (type) {
            VilkårType.PASS_BARN,
            VilkårType.LØPENDE_UTGIFTER_EN_BOLIG,
            VilkårType.LØPENDE_UTGIFTER_TO_BOLIGER,
            -> {
                validerFørsteOgSisteDagIValgtMåned(fom, tom)
                validerPåkrevdBeløpHvisOppfylt()
            }

            VilkårType.UTGIFTER_OVERNATTING -> {
                validerPåkrevdBeløpHvisOppfylt()
            }

            VilkårType.DAGLIG_REISE -> {
                // Dette er kun for tester foreløpig
            }

            VilkårType.DAGLIG_REISE_PIGGDEKK -> {
                // Dette er kun for tester foreløpig
            }

            VilkårType.REISE_TIL_SAMLING -> {
                // TODO skal det være noe her?
            }

            VilkårType.ROAH_OPPSTART_AVSLUTNING,
            VilkårType.ROAH_HJEMREISE,
            VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
            -> {
                // Dette er kun for tester foreløpig
            }

            VilkårType.FLYTTING_TSO,
            VilkårType.FLYTTING_TSR,
            -> Unit

            VilkårType.REISE_ARBEID -> require(fom == tom) { "Reise til arbeid må ha én reisedato" }

            VilkårType.EKSEMPEL -> {
                // Dette er kun for tester foreløpig
            }

            else -> error("Må ta stilling til validering av fom/tom. Eks om vilkåret bruker dato eller månedsvelger")
        }
    }

    private fun validerPåkrevdBeløpHvisOppfylt() {
        if (
            resultat == Vilkårsresultat.OPPFYLT &&
            !erFremtidigUtgift &&
            type != VilkårType.DAGLIG_REISE &&
            type != VilkårType.DAGLIG_REISE_PIGGDEKK
        ) {
            require(utgift != null) { "Utgift er påkrevd når resultat er oppfylt" }
        }
    }

    private fun validerFørsteOgSisteDagIValgtMåned(
        fom: LocalDate,
        tom: LocalDate,
    ) {
        require(fom.erFørsteDagIMåneden()) {
            "For vilkår=$type skal FOM være første dagen i måneden"
        }
        require(tom.erSisteDagIMåneden()) {
            "For vilkår=$type skal TOM være siste dagen i måneden"
        }
    }

    fun skalKopieres(): Boolean {
        if (status == VilkårStatus.SLETTET) return false
        if (fom == null || tom == null) return false

        return true
    }

    fun markerSlettet(slettetKommentar: String): Vilkår =
        copy(
            status = VilkårStatus.SLETTET,
            resultat = Vilkårsresultat.SLETTET,
            slettetKommentar = slettetKommentar,
        )

    fun kopierTilBehandling(
        nyBehandlingId: BehandlingId,
        barnIdINyBehandling: BarnId? = null,
    ): Vilkår =
        copy(
            id = VilkårId.random(),
            status = VilkårStatus.UENDRET,
            behandlingId = nyBehandlingId,
            sporbar = Sporbar(),
            barnId = barnIdINyBehandling,
            opphavsvilkår = opphavsvilkårForKopiertVilkår(),
        )

    /**
     * I tilfelle man endrer et vilkår fra [erFremtidigUtgift] fra true til false, så får vilkåret status [VilkårStatus.NY]
     * Hvis man sen slettes vilkåret slettes det permanent
     */
    fun kanSlettesPemanent() = status == VilkårStatus.NY || erFremtidigUtgift

    /**
     * Brukes når man skal gjenbruke denne vilkårsvurderingen i en annan vilkårsvurdering
     * Hvis vilkåret er uendret skal gjenbruke det forrige opphavsvilkåret då vilkåret er uendret
     * Men dersom det har blitt endret eller nytt i denne behandlingen skal man peke til at det ble vurdert i denne behandlingen
     * Liknende som [no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperiode.forrigeVilkårPeriodeIdForKopiertVilkår]
     */
    private fun opphavsvilkårForKopiertVilkår(): Opphavsvilkår =
        when (status) {
            VilkårStatus.SLETTET -> error("Skal ikke kopiere vilkår som er slettet")
            VilkårStatus.UENDRET -> opphavsvilkår ?: error("Forventer at vilkår med status=$status har opphavsvilkår")

            null,
            VilkårStatus.NY,
            VilkårStatus.ENDRET,
            -> Opphavsvilkår(behandlingId, sporbar.endret.endretTid)
        }
}

fun List<Vilkår>.utledVurderinger(
    vilkårType: VilkårType,
    regelId: RegelId,
) = this
    .filter { it.type == vilkårType }
    .flatMap { it.delvilkårsett }
    .flatMap { it.vurderinger }
    .filter { it.regelId == regelId }

/**
 * Inneholder informasjon fra hvilken behandling dette vilkår ble gjenrukt fra
 * Hvis man gjenbruker et vilkår som allerede er gjenbrukt fra en annen behandling,
 * så skal man peke til den opprinnelige behandlingen. Dvs
 * Behandling A
 * Behandling B gjenbruker fra behandling A
 * Behandling C gjenbruker fra B, men peker mot A sitt vilkår
 */
data class Opphavsvilkår(
    val behandlingId: BehandlingId,
    val vurderingstidspunkt: LocalDateTime,
)

// Ingen støtte for å ha en liste direkt i entiteten, wrapper+converter virker
data class DelvilkårWrapper(
    val delvilkårsett: List<Delvilkår>,
)

data class Delvilkår(
    val resultat: Vilkårsresultat = Vilkårsresultat.IKKE_TATT_STILLING_TIL,
    val vurderinger: List<Vurdering>,
) {
    // regelId for første svaret er det samme som hovedregel
    val hovedregel = vurderinger.first().regelId
}

data class Vurdering(
    val regelId: RegelId,
    val svar: SvarId? = null,
    val begrunnelse: String? = null,
)

fun List<Vurdering>.harSvar(svarId: SvarId) = this.any { it.svar == svarId }

enum class Vilkårsresultat(
    val beskrivelse: String,
) {
    OPPFYLT("Vilkåret er oppfylt når alle delvilkår er oppfylte"),
    AUTOMATISK_OPPFYLT("Delvilkår er oppfylt med automatisk beregning"),
    IKKE_OPPFYLT("Vilkåret er ikke oppfylt hvis alle delvilkår er oppfylt eller ikke oppfylt, men minimum 1 ikke oppfylt"),
    IKKE_AKTUELL("Hvis søknaden/pdl data inneholder noe som gjør att delvilkåret ikke må besvares"),
    IKKE_TATT_STILLING_TIL("Init state, eller att brukeren ikke svaret på hele delvilkåret"),
    SKAL_IKKE_VURDERES("Saksbehandleren kan sette att ett delvilkår ikke skal vurderes"),
    SLETTET("Vilkår er slettet"),
    ;

    fun erOppfylt() = this == OPPFYLT || this == AUTOMATISK_OPPFYLT

    fun oppfyltEllerIkkeOppfylt() = this == OPPFYLT || this == IKKE_OPPFYLT

    fun erIkkeDelvilkårsresultat() = this != AUTOMATISK_OPPFYLT
}

/**
 * @param gjelderStønader er for stønadsspesifike regler
 */
enum class VilkårType(
    val beskrivelse: String,
    val gjelderStønader: List<Stønadstype>,
) {
    EKSEMPEL("Eksempel", listOf()),
    EKSEMPEL2("Eksempel 2", listOf()),

    // Barnetilsyn
    PASS_BARN("Pass av barn", listOf(Stønadstype.BARNETILSYN)),

    // Boutgifter
    UTGIFTER_OVERNATTING("Utgifter overnatting", listOf(Stønadstype.BOUTGIFTER)),
    LØPENDE_UTGIFTER_EN_BOLIG("Løpende utgifter en bolig", listOf(Stønadstype.BOUTGIFTER)),
    LØPENDE_UTGIFTER_TO_BOLIGER("Løpende utgifter to boliger", listOf(Stønadstype.BOUTGIFTER)),

    // Daglig reise
    DAGLIG_REISE(
        "Daglige reiser",
        listOf(Stønadstype.DAGLIG_REISE_TSO, Stønadstype.DAGLIG_REISE_TSR),
    ),
    DAGLIG_REISE_PIGGDEKK(
        "Piggdekkavgift for daglige reiser",
        listOf(Stønadstype.DAGLIG_REISE_TSO, Stønadstype.DAGLIG_REISE_TSR),
    ),

    // Reise til samling
    REISE_TIL_SAMLING(
        "Reise til samling",
        listOf(Stønadstype.REISE_TIL_SAMLING_TSO),
    ),

    // Reise oppstart, avslutning og hjemreise
    ROAH_OPPSTART_AVSLUTNING(
        "Reise ved oppstart eller avslutning",
        listOf(
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
        ),
    ),
    ROAH_HJEMREISE(
        "Hjemreise",
        listOf(
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
        ),
    ),
    ROAH_MIDLERTIDIG_BOSTED_PERIODE(
        "Midlertidig bosted i perioden",
        listOf(
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
        ),
    ),

    // Flytting
    FLYTTING_TSO(
        "Flytting for TSO",
        listOf(Stønadstype.FLYTTING_TSO),
    ),
    FLYTTING_TSR(
        "Flytting for TSR",
        listOf(Stønadstype.FLYTTING_TSR),
    ),
    REISE_ARBEID(
        "Reise for å komme i arbeid",
        listOf(Stønadstype.REISE_ARBEID),
    ),
    ;

    fun gjelderFlereBarn(): Boolean = this == PASS_BARN

    fun erLøpendeUtgifterBo(): Boolean = (this == LØPENDE_UTGIFTER_EN_BOLIG || this == LØPENDE_UTGIFTER_TO_BOLIGER)

    companion object {
        fun hentVilkårForStønad(stønadstype: Stønadstype): List<VilkårType> =
            entries.filter {
                it.gjelderStønader.contains(stønadstype)
            }
    }

    fun kreverYearMonthDatoer(): Boolean = this == LØPENDE_UTGIFTER_EN_BOLIG || this == LØPENDE_UTGIFTER_TO_BOLIGER || this == PASS_BARN
}

enum class VilkårStatus {
    NY,
    ENDRET,
    UENDRET,
    SLETTET,
}
