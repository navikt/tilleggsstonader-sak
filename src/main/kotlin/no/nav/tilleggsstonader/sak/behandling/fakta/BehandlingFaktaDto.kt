package no.nav.tilleggsstonader.sak.behandling.fakta

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.Hovedytelse
import no.nav.tilleggsstonader.kontrakter.søknad.JaNei
import no.nav.tilleggsstonader.kontrakter.søknad.felles.AnnenAktivitetType
import no.nav.tilleggsstonader.kontrakter.søknad.felles.DrivstoffType
import no.nav.tilleggsstonader.kontrakter.søknad.felles.Transportmiddel
import no.nav.tilleggsstonader.kontrakter.søknad.felles.TypePengestøtte
import no.nav.tilleggsstonader.kontrakter.søknad.felles.ÅrsakKanIkkeBenytteEgenBil
import no.nav.tilleggsstonader.kontrakter.søknad.felles.ÅrsakKanIkkeBenytteOffentligTransport
import no.nav.tilleggsstonader.kontrakter.søknad.felles.ÅrsakOppholdUtenforNorge
import no.nav.tilleggsstonader.kontrakter.søknad.flytting.Flyttemåte
import no.nav.tilleggsstonader.kontrakter.søknad.flytting.Flytteårsak
import no.nav.tilleggsstonader.kontrakter.søknad.flytting.UtgifterDekketPåAnnenMåte
import no.nav.tilleggsstonader.kontrakter.søknad.læremidler.AnnenUtdanningType
import no.nav.tilleggsstonader.kontrakter.søknad.passavbarn.TypeBarnepass
import no.nav.tilleggsstonader.kontrakter.søknad.passavbarn.ÅrsakBarnepass
import no.nav.tilleggsstonader.kontrakter.søknad.roah.ROAHTypeReise
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.BarnetilsynEF
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.LeveringOgHentingIBarnehage
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.OffentligTransport
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.PrivatTransport
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.ReiseAdresse
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.Reiseperiode
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.TypeUtdanning
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.Utgifter
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME)
@JsonSubTypes(
    JsonSubTypes.Type(BehandlingFaktaPassAvBarnDto::class, name = "BARNETILSYN"),
    JsonSubTypes.Type(BehandlingFaktaLæremidlerDto::class, name = "LÆREMIDLER"),
    JsonSubTypes.Type(BehandlingFaktaBoutgifterDto::class, name = "BOUTGIFTER"),
    JsonSubTypes.Type(BehandlingFaktaDagligReiseDto::class, name = "DAGLIG_REISE_TSO"),
    JsonSubTypes.Type(BehandlingFaktaDagligReiseDto::class, name = "DAGLIG_REISE_TSR"),
    JsonSubTypes.Type(BehandlingFaktaReiseTilSamlingDto::class, name = "REISE_TIL_SAMLING_TSO"),
    JsonSubTypes.Type(BehandlingFaktaReiseTilSamlingDto::class, name = "REISE_TIL_SAMLING_TSR"),
    JsonSubTypes.Type(
        BehandlingFaktaReiseOppstartAvslutningHjemreiseDto::class,
        name = "REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO",
    ),
    JsonSubTypes.Type(
        BehandlingFaktaReiseOppstartAvslutningHjemreiseDto::class,
        name = "REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR",
    ),
    JsonSubTypes.Type(BehandlingFaktaFlyttingDto::class, name = "FLYTTING_TSO"),
    JsonSubTypes.Type(BehandlingFaktaFlyttingDto::class, name = "FLYTTING_TSR"),
    JsonSubTypes.Type(BehandlingFaktaReiseArbeidDto::class, name = "REISE_ARBEID"),
)
sealed interface BehandlingFaktaDto {
    val søknadMottattTidspunkt: LocalDateTime?
    val hovedytelse: FaktaHovedytelse?
    val dokumentasjon: FaktaDokumentasjon?
    val arena: ArenaFakta?
}

data class BehandlingFaktaReiseArbeidDto(
    override val arena: ArenaFakta?,
) : BehandlingFaktaDto {
    override val søknadMottattTidspunkt: LocalDateTime? = null
    override val hovedytelse: FaktaHovedytelse? = null
    override val dokumentasjon: FaktaDokumentasjon? = null
}

data class BehandlingFaktaPassAvBarnDto(
    override val søknadMottattTidspunkt: LocalDateTime?,
    override val hovedytelse: FaktaHovedytelse,
    override val dokumentasjon: FaktaDokumentasjon?,
    override val arena: ArenaFakta?,
    val aktivitet: FaktaAktivitet,
    val barn: List<FaktaBarn>,
) : BehandlingFaktaDto

data class BehandlingFaktaLæremidlerDto(
    override val søknadMottattTidspunkt: LocalDateTime?,
    override val hovedytelse: FaktaHovedytelse,
    override val dokumentasjon: FaktaDokumentasjon?,
    override val arena: ArenaFakta?,
    val utdanning: FaktaUtdanning,
    val alder: Int?,
) : BehandlingFaktaDto

data class BehandlingFaktaBoutgifterDto(
    override val søknadMottattTidspunkt: LocalDateTime?,
    override val hovedytelse: FaktaHovedytelse? = null,
    override val dokumentasjon: FaktaDokumentasjon? = null,
    override val arena: ArenaFakta?,
    val aktiviteter: FaktaAktivitet,
    val personopplysninger: FaktaPersonopplysninger,
    val boligEllerOvernatting: FaktaBoligEllerOvernatting?,
) : BehandlingFaktaDto

data class BehandlingFaktaDagligReiseDto(
    override val søknadMottattTidspunkt: LocalDateTime? = LocalDateTime.now(),
    override val hovedytelse: FaktaHovedytelse? = null,
    override val dokumentasjon: FaktaDokumentasjon? = null,
    override val arena: ArenaFakta? = null,
    val aktiviteter: FaktaAktivitetDagligReise,
    val reiser: List<FaktaReise>?,
    val personopplysninger: FaktaPersonopplysninger,
) : BehandlingFaktaDto

data class BehandlingFaktaReiseTilSamlingDto(
    override val søknadMottattTidspunkt: LocalDateTime? = LocalDateTime.now(),
    override val hovedytelse: FaktaHovedytelse? = null,
    override val dokumentasjon: FaktaDokumentasjon? = null,
    override val arena: ArenaFakta? = null,
    val aktiviteter: FaktaAktivitetReiseTilSamling,
    val samlinger: List<FaktaSamling>,
    val avreiseadresse: FaktaAvreiseadresse?,
) : BehandlingFaktaDto

data class BehandlingFaktaReiseOppstartAvslutningHjemreiseDto(
    override val søknadMottattTidspunkt: LocalDateTime? = null,
    override val hovedytelse: FaktaHovedytelse? = null,
    override val dokumentasjon: FaktaDokumentasjon? = null,
    override val arena: ArenaFakta? = null,
    val aktivitet: FaktaAktivitet? = null,
    val adresser: FaktaROAHAdresser? = null,
    val barnOgSærligeBehov: FaktaROAHBarnOgSærligeBehov? = null,
    val reiser: List<FaktaROAHReise> = emptyList(),
) : BehandlingFaktaDto

data class FaktaROAHAdresser(
    val måBoBorteHjemmefra: JaNei?,
    val periodeMidlertidigBosted: FaktaROAHPeriodeMidlertidigBosted?,
    val adresseOriginaltBosted: FaktaROAHOriginaltBosted?,
    val adresseMidlertidigBosted: FaktaAdresse?,
)

data class FaktaROAHPeriodeMidlertidigBosted(
    val fomFlyttedato: LocalDate?,
    val tomFlyttedato: LocalDate?,
)

data class FaktaROAHOriginaltBosted(
    val skalReiseFraFolkeregistrertAdresse: JaNei?,
    val adresseOriginaltBosted: FaktaAdresse?,
)

data class FaktaROAHBarnOgSærligeBehov(
    val harBarnUnder18SomHarFlyttetMed: JaNei?,
    val hvilkeBarnFlytterMed: List<String>?,
    val harBarnHjemmeUnder4Klasse: JaNei?,
    val harSærligeBehovForFlereHjemreiser: JaNei?,
)

data class FaktaROAHReise(
    val typeReise: ROAHTypeReise?,
    val fom: LocalDate?,
    val tom: LocalDate?,
    val reisemåte: FaktaReisemåte?,
)

data class BehandlingFaktaFlyttingDto(
    override val søknadMottattTidspunkt: LocalDateTime? = null,
    override val hovedytelse: FaktaHovedytelse? = null,
    override val dokumentasjon: FaktaDokumentasjon? = null,
    override val arena: ArenaFakta? = null,
    val flyttingDetaljer: FaktaFlyttingDetaljer? = null,
    val erRegistrertSomArbeidssøker: JaNei? = null,
) : BehandlingFaktaDto

data class FaktaFlyttingDetaljer(
    val årsak: Flytteårsak,
    val flyttedato: LocalDate,
    val adresse: FaktaAdresse,
    val flyttemåte: Flyttemåte,
    val utgifterDekketPåAnnenMåte: UtgifterDekketPåAnnenMåte,
    val utgifterEgenFlytting: FaktaUtgifterEgenFlytting?,
    val flyttetilbud: List<FaktaFlyttetilbud>?,
    val skalFlytteFraFolkeregistrertAdresse: JaNei,
    val adresseDetSkalFlyttesFra: FaktaAdresse,
)

data class FaktaAdresse(
    val gateadresse: String?,
    val postnummer: String?,
    val poststed: String?,
    val landkode: String?,
)

data class FaktaUtgifterEgenFlytting(
    val avstand: BigDecimal,
    val drivstoffType: DrivstoffType,
    val hengerleie: BigDecimal?,
    val leiebil: BigDecimal?,
    val bom: BigDecimal?,
    val parkering: BigDecimal?,
    val ferje: BigDecimal?,
    val annet: BigDecimal?,
)

data class FaktaFlyttetilbud(
    val navn: String,
    val beløp: BigDecimal,
)

data class FaktaAvreiseadresse(
    val skalReiseFraFolkeregistrertAdresse: JaNei?,
    val adresseDetSkalReisesFra: ReiseAdresse?,
)

data class FaktaSamling(
    val fom: LocalDate,
    val tom: LocalDate,
    val erObligatorisk: JaNei,
    val adresse: ReiseAdresse,
    val antallKilometerEnVei: String,
    val reisemåte: FaktaReisemåte?,
)

data class FaktaReisemåte(
    val hvilkeTransportmidlerBleBenyttet: List<Transportmiddel>?,
    val unntakFraOffentligTransport: FaktaUnntakFraOffentligTransport?,
    val unntakFraPrivatBil: List<ÅrsakKanIkkeBenytteEgenBil>?,
    val offentligTransport: FaktaOffentligTransportInfo?,
    val privatBil: FaktaPrivatBilInfo?,
    val drosje: FaktaDrosjeInfo?,
)

data class FaktaOffentligTransportInfo(
    val totalUtgifterOffentligTransport: String?,
)

data class FaktaPrivatBilInfo(
    val benyttetEgenBil: JaNei?,
    val betalteForReisen: JaNei?,
    val infoBilKunDelerAvStrekning: FaktaInfoBilKunDelerAvStrekning?,
    val utgifterPrivatBil: FaktaUtgifterPrivatBil?,
)

data class FaktaDrosjeInfo(
    val harTTKort: JaNei?,
)

data class FaktaUnntakFraOffentligTransport(
    val årsaker: List<ÅrsakKanIkkeBenytteOffentligTransport>?,
    val leveringOgHentingIBarnehage: FaktaLeveringOgHentingIBarnehage?,
    val beskrivelseAvNødvendigUtstyr: String? = null,
)

data class FaktaLeveringOgHentingIBarnehage(
    val gateadresse: String?,
    val postnummer: String?,
)

data class FaktaUtgifterPrivatBil(
    val bompenger: String?,
    val ferge: String?,
    val piggdekkavgift: String?,
    val parkering: String?,
    val drivstoffType: DrivstoffType?,
)

data class FaktaInfoBilKunDelerAvStrekning(
    val strekningHvorBilBleBenyttet: String?,
    val antallKilometerKjørt: String?,
)

data class FaktaHovedytelse(
    val søknadsgrunnlag: SøknadsgrunnlagHovedytelse?,
)

data class FaktaUtdanning(
    val søknadsgrunnlag: SøknadsgrunnlagUtdanning?,
)

data class FaktaPersonopplysninger(
    val søknadsgrunnlag: FaktaPersonopplysningerSøknadsgrunnlag?,
)

data class FaktaPersonopplysningerSøknadsgrunnlag(
    val adresse: String?,
)

data class SøknadsgrunnlagHovedytelse(
    val hovedytelse: List<Hovedytelse>,
    val arbeidOgOpphold: FaktaArbeidOgOpphold?,
    val harNedsattArbeidsevne: JaNei?,
)

data class SøknadsgrunnlagUtdanning(
    val aktiviteter: List<String>?,
    val annenUtdanning: AnnenUtdanningType?,
    val harRettTilUtstyrsstipend: HarRettTilUtstyrsstipendDto?,
    val harFunksjonsnedsettelse: JaNei,
)

data class HarRettTilUtstyrsstipendDto(
    val erLærlingEllerLiknende: JaNei?,
    val harTidligereFullførtVgs: JaNei?,
    val tarOpplæringVgsSamtidig: JaNei?,
)

data class FaktaArbeidOgOpphold(
    val jobberIAnnetLand: JaNei?,
    val jobbAnnetLand: String?,
    val harPengestøtteAnnetLand: List<TypePengestøtte>?,
    val pengestøtteAnnetLand: String?,
    val harOppholdUtenforNorgeSiste12mnd: JaNei?,
    val oppholdUtenforNorgeSiste12mnd: List<FaktaOppholdUtenforNorge>,
    val harOppholdUtenforNorgeNeste12mnd: JaNei?,
    val oppholdUtenforNorgeNeste12mnd: List<FaktaOppholdUtenforNorge>,
)

data class FaktaOppholdUtenforNorge(
    val land: String,
    val årsak: List<ÅrsakOppholdUtenforNorge>,
    val fom: LocalDate,
    val tom: LocalDate,
)

data class FaktaAktivitet(
    val søknadsgrunnlag: SøknadsgrunnlagAktivitet?,
)

data class FaktaAktivitetDagligReise(
    val aktivitet: FaktaAktivitet,
)

data class FaktaAktivitetReiseTilSamling(
    val aktivitet: FaktaAktivitet,
)

data class SøknadsgrunnlagAktivitet(
    val aktiviteter: List<String>?,
    val annenAktivitet: AnnenAktivitetType?,
    val lønnetAktivitet: JaNei?,
    val dekkesUtgiftenAvAndre: DekkesUtgiftenAvAndre?,
)

data class DekkesUtgiftenAvAndre(
    val typeUtdanning: TypeUtdanning?,
    val lærling: JaNei?,
    val arbeidsgiverDekkerUtgift: JaNei?,
    val erUnder25år: JaNei?,
    val betalerForReisenTilSkolenSelv: JaNei?,
    val lønnetAktivitet: JaNei?,
)

data class FaktaBarn(
    val ident: String,
    val barnId: BarnId,
    val registergrunnlag: RegistergrunnlagBarn,
    val søknadgrunnlag: SøknadsgrunnlagBarn?,
    val vilkårFakta: VilkårFaktaBarn,
)

data class FaktaReise(
    val skalReiseFraFolkeregistrertAdresse: JaNei?,
    val adresseDetSkalReisesFra: ReiseAdresse?,
    val reiseAdresse: ReiseAdresse?,
    val periode: Reiseperiode,
    val dagerPerUke: String,
    val harMerEnn6KmReisevei: JaNei,
    val lengdeReisevei: Double?,
    val harBehovForTransportUavhengigAvReisensLengde: JaNei?,
    val leveringOgHentingIBarnehage: LeveringOgHentingIBarnehage?,
    val kanReiseMedOffentligTransport: JaNei,
    val offentligTransport: OffentligTransport?,
    val privatTransport: PrivatTransport?,
)

/**
 * Kan brukes for å automatisk sette info på vilkår
 */
data class VilkårFaktaBarn(
    val harFullførtFjerdetrinn: JaNei?,
)

data class FaktaDokumentasjon(
    val journalpostId: String,
    val dokumentasjon: List<Dokumentasjon>,
)

data class Dokumentasjon(
    val type: String,
    val dokumenter: List<Dokument>,
    @JsonInclude(JsonInclude.Include.NON_NULL)
    val identBarn: String? = null,
)

data class Dokument(
    val dokumentInfoId: String,
)

data class RegistergrunnlagBarn(
    val navn: String,
    val fødselsdato: LocalDate?,
    val alder: Int?,
    val dødsdato: LocalDate?,
    val saksinformasjonAndreForeldre: SaksinformasjonAndreForeldre?,
)

data class SaksinformasjonAndreForeldre(
    val hentetTidspunkt: LocalDateTime,
    val harBehandlingUnderArbeid: Boolean,
    val vedtaksperioderBarn: List<Datoperiode>,
    @get:JsonInclude(JsonInclude.Include.NON_NULL)
    val barnetilsynEF: BarnetilsynEF? = null,
)

data class SøknadsgrunnlagBarn(
    val type: TypeBarnepass,
    val startetIFemte: JaNei?,
    val utgifter: Utgifter?,
    val årsak: ÅrsakBarnepass?,
)

data class ArenaFakta(
    val vedtakTom: LocalDate?,
)
