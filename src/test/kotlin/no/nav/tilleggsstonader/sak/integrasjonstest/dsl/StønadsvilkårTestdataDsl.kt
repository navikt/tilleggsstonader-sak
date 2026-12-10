package no.nav.tilleggsstonader.sak.integrasjonstest.dsl

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.integrasjonstest.testdata.tilLagreDagligReiseDto
import no.nav.tilleggsstonader.sak.integrasjonstest.testdata.tilLagreVilkårFlyttingDto
import no.nav.tilleggsstonader.sak.integrasjonstest.testdata.tilLagreVilkårReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.util.lagreDagligReiseDto
import no.nav.tilleggsstonader.sak.util.lagreDagligReisePrivatBilDto
import no.nav.tilleggsstonader.sak.util.lagrePrivatBilReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.util.lagreReiseOppstartAvslutningHjemreiseDto
import no.nav.tilleggsstonader.sak.util.lagreReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReiseOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReisePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReiseUbestemtDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDelperiodePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.LagreVilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.SlettVilkårRequestDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.VilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.BoutgifterEnBoligDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.LagreVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.OpprettVilkårDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SlettVilkårRequest
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SvarOgBegrunnelseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SvarPåVilkårDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.VilkårsvurderingDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.tilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.flytting.dto.DokumenterteUtgifterDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.flytting.dto.FaktaFlytteSelvDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.flytting.dto.FaktaFlyttebyråDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.flytting.dto.FlyttebyråTilbudDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.flytting.dto.LagreVilkårFlyttingDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.flytting.dto.SlettVilkårFlyttingRequestDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.flytting.dto.VilkårFlyttingDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.BoutgifterRegelTestUtil.oppfylteDelvilkårLøpendeUtgifterEnBolig
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.FlyttingRegelTestUtil.oppfylteSvarFlytteSelvDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.FlyttingRegelTestUtil.oppfylteSvarFlyttebyråDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.PassBarnRegelTestUtil.oppfylteDelvilkårPassBarnDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.ROAHTestUtil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseTilSamling.dto.LagreVilkårReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseTilSamling.dto.VilkårReiseTilSamlingDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.VilkårperiodeDto
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseTilSamling.dto.SlettVilkårRequestDto as SlettVilkårReiseTilSamlingRequestDto

@BehandlingTestdataDslMarker
class StønadsvilkårTestdataDsl {
    internal val opprettScope = OpprettStønadsvilkårDsl()
    internal val opprettFlyttingScope = mutableListOf<(BehandlingId) -> LagreVilkårFlyttingDto>()
    internal val update = mutableListOf<(VilkårsvurderingDto) -> SvarPåVilkårDto>()
    internal val updateDagligReise =
        mutableListOf<(List<VilkårDagligReiseDto>, List<VilkårperiodeDto>) -> Pair<VilkårId, LagreVilkårDagligReiseDto>>()
    internal val delete = mutableListOf<(VilkårsvurderingDto) -> SlettVilkårRequest>()
    internal val deleteDagligReise =
        mutableListOf<(List<VilkårDagligReiseDto>) -> Pair<VilkårId, SlettVilkårRequestDto>>()

    fun opprett(builder: OpprettStønadsvilkårDsl.() -> Unit) {
        opprettScope.apply(builder)
    }

    fun flyttingByrå(
        flyttedato: LocalDate,
        tilbudPriser: List<Int>,
        erUtgifterDokumentert: Boolean,
        svar: Map<RegelId, SvarOgBegrunnelseDto> = oppfylteSvarFlyttebyråDto(),
    ) {
        opprettFlyttingScope += {
            LagreVilkårFlyttingDto(
                flyttedato = flyttedato,
                svar = svar,
                fakta =
                    FaktaFlyttebyråDto(
                        tilbud =
                            tilbudPriser.mapIndexed { index, pris ->
                                FlyttebyråTilbudDto(navn = "Syntetisk tilbud ${index + 1}", pris = pris)
                            },
                        adresse = "Syntetisk adresse",
                        dokumenterteUtgifter =
                            DokumenterteUtgifterDto(
                                if (erUtgifterDokumentert) SvarJaNei.JA else SvarJaNei.NEI,
                                "Kvittering fra flyttebyrå",
                            ),
                        nødvendigUtgift = NødvendigUtgiftDto(SvarJaNei.JA, null),
                        beløpSomKanDekkes = null,
                    ),
            )
        }
    }

    fun flyttingEgenKjøring(
        flyttedato: LocalDate,
        avstandEnVei: Int,
        henger: Int? = null,
        leiebil: Int? = null,
        bompenger: Int? = null,
        ferge: Int? = null,
        parkering: Int? = null,
        annet: Int? = null,
        erUtgifterDokumentert: Boolean = true,
        svar: Map<RegelId, SvarOgBegrunnelseDto> = oppfylteSvarFlytteSelvDto(),
    ) {
        opprettFlyttingScope += {
            LagreVilkårFlyttingDto(
                flyttedato = flyttedato,
                svar = svar,
                fakta =
                    FaktaFlytteSelvDto(
                        dokumenterteUtgifter =
                            DokumenterteUtgifterDto(
                                if (erUtgifterDokumentert) SvarJaNei.JA else SvarJaNei.NEI,
                                "Kvittering fra flyttebyrå",
                            ),
                        avstandEnVei = avstandEnVei,
                        henger = henger?.toBigDecimal(),
                        leiebil = leiebil?.toBigDecimal(),
                        bompenger = bompenger?.toBigDecimal(),
                        ferge = ferge?.toBigDecimal(),
                        parkering = parkering?.toBigDecimal(),
                        annet = annet?.toBigDecimal(),
                        adresse = "Syntetisk adresse",
                        nødvendigUtgift = NødvendigUtgiftDto(SvarJaNei.JA, null),
                    ),
            )
        }
    }

    fun oppdater(block: (vilkårsvurderingDto: VilkårsvurderingDto) -> SvarPåVilkårDto) {
        update += block
    }

    fun oppdaterDagligReise(
        block: (
            vilkårDagligReise: List<VilkårDagligReiseDto>,
            aktiviteter: List<VilkårperiodeDto>,
        ) -> Pair<VilkårId, LagreVilkårDagligReiseDto>,
    ) {
        updateDagligReise += block
    }

    fun oppdaterEnesteDagligeReise(endre: LagreVilkårDagligReiseDto.() -> LagreVilkårDagligReiseDto) {
        oppdaterDagligReise { perioder, _ ->
            val periode = perioder.single()
            periode.id to periode.tilLagreDagligReiseDto().endre()
        }
    }

    /**
     * Endrer fakta på den eneste daglige reisen (privat bil), uten at testen trenger å caste eller kopiere selv.
     */
    fun endrePrivatBilFakta(endre: FaktaDagligReisePrivatBilDto.() -> FaktaDagligReisePrivatBilDto) {
        oppdaterEnesteDagligeReise {
            copy(fakta = (fakta as FaktaDagligReisePrivatBilDto).endre())
        }
    }

    /**
     * Endrer alle fakta-delperioder på den eneste daglige reisen (privat bil).
     */
    fun endrePrivatBilFaktaDelperioder(endre: (FaktaDelperiodePrivatBilDto) -> FaktaDelperiodePrivatBilDto) {
        endrePrivatBilFakta {
            copy(faktaDelperioder = faktaDelperioder.map(endre))
        }
    }

    fun oppdaterDatoPåEnesteDagligeReise(
        fom: LocalDate,
        tom: LocalDate,
    ) {
        oppdaterEnesteDagligeReise {
            when (this.fakta) {
                is FaktaDagligReisePrivatBilDto ->
                    copy(
                        fom = fom,
                        tom = tom,
                        fakta =
                            fakta.copy(
                                faktaDelperioder =
                                    this.fakta.faktaDelperioder.mapIndexed { index, delperiode ->
                                        when (index) {
                                            0.takeIf { this.fakta.faktaDelperioder.size == 1 } ->
                                                delperiode.copy(
                                                    fom = fom,
                                                    tom = tom,
                                                )

                                            0 -> delperiode.copy(fom = fom)
                                            this.fakta.faktaDelperioder.lastIndex -> delperiode.copy(tom = tom)
                                            else -> delperiode
                                        }
                                    },
                            ),
                    )

                is FaktaDagligReiseOffentligTransportDto ->
                    copy(
                        fom = fom,
                        tom = tom,
                    )

                is FaktaDagligReiseUbestemtDto -> error("Uforventet type ${FaktaDagligReiseUbestemtDto::class}")
            }
        }
    }

    fun slett(block: (vilkårsvurderingDto: VilkårsvurderingDto) -> SlettVilkårRequest) {
        delete += block
    }

    fun slettDagligReise(block: (vilkårDagligReise: List<VilkårDagligReiseDto>) -> Pair<VilkårId, SlettVilkårRequestDto>) {
        deleteDagligReise += block
    }

    internal val updateReiseTilSamling =
        mutableListOf<(List<VilkårReiseTilSamlingDto>) -> Pair<VilkårId, LagreVilkårReiseTilSamlingDto>>()
    internal val deleteReiseTilSamling =
        mutableListOf<(List<VilkårReiseTilSamlingDto>) -> Pair<VilkårId, SlettVilkårReiseTilSamlingRequestDto>>()

    fun oppdaterReiseTilSamling(
        block: (vilkårReiseTilSamling: List<VilkårReiseTilSamlingDto>) -> Pair<VilkårId, LagreVilkårReiseTilSamlingDto>,
    ) {
        updateReiseTilSamling += block
    }

    fun slettReiseTilSamling(
        block: (vilkårReiseTilSamling: List<VilkårReiseTilSamlingDto>) -> Pair<VilkårId, SlettVilkårReiseTilSamlingRequestDto>,
    ) {
        deleteReiseTilSamling += block
    }

    /**
     * Endrer reisen med gitt [reiseId] (eller den eneste reisen dersom [reiseId] ikke er oppgitt), uten at
     * testen selv trenger å slå opp vilkårId eller bygge en [LagreVilkårReiseTilSamlingDto] fra bunnen.
     */
    fun endreReiseTilSamling(
        reiseId: ReiseId? = null,
        endre: LagreVilkårReiseTilSamlingDto.() -> LagreVilkårReiseTilSamlingDto,
    ) {
        oppdaterReiseTilSamling { vilkår ->
            val treff = reiseId?.let { id -> vilkår.single { it.reiseId == id } } ?: vilkår.single()
            treff.id to treff.tilLagreVilkårReiseTilSamlingDto().endre()
        }
    }

    /**
     * Sletter reisen med gitt [reiseId] (eller den eneste reisen dersom [reiseId] ikke er oppgitt).
     */
    fun fjernReiseTilSamling(reiseId: ReiseId? = null) {
        slettReiseTilSamling { vilkår ->
            val treff = reiseId?.let { id -> vilkår.single { it.reiseId == id } } ?: vilkår.single()
            treff.id to SlettVilkårReiseTilSamlingRequestDto(kommentar = "Slettet i test")
        }
    }

    internal val updateFlytting =
        mutableListOf<(List<VilkårFlyttingDto>) -> Pair<VilkårId, LagreVilkårFlyttingDto>>()
    internal val deleteFlytting =
        mutableListOf<(List<VilkårFlyttingDto>) -> Pair<VilkårId, SlettVilkårFlyttingRequestDto>>()

    fun oppdaterFlytting(block: (vilkårFlytting: List<VilkårFlyttingDto>) -> Pair<VilkårId, LagreVilkårFlyttingDto>) {
        updateFlytting += block
    }

    fun endreFlytting(
        vilkårId: VilkårId? = null,
        endre: LagreVilkårFlyttingDto.() -> LagreVilkårFlyttingDto,
    ) {
        oppdaterFlytting { vilkår ->
            val treff =
                vilkårId?.let { id -> vilkår.single { it.id == id } }
                    ?: vilkår.single()
            treff.id to treff.tilLagreVilkårFlyttingDto().endre()
        }
    }

    fun fjernFlytting() {
        deleteFlytting += { vilkår ->
            vilkår.single().id to SlettVilkårFlyttingRequestDto(kommentar = "Slettet i test")
        }
    }
}

@BehandlingTestdataDslMarker
class OpprettStønadsvilkårDsl {
    private val dtoer = mutableListOf<(BehandlingId, Collection<BarnId>, List<VilkårperiodeDto>) -> LagreVilkår>()
    private val paraplyer = mutableListOf<(List<VilkårperiodeDto>) -> ROAHParaplyTestdata>()

    fun offentligTransport(
        fom: LocalDate,
        tom: LocalDate,
        tiltaksvariant: TypeAktivitet = TypeAktivitet.GRUPPEAMO,
    ) {
        dtoer += { _, _, _ ->
            lagreDagligReiseDto(fom = fom, tom = tom, tiltaksvariant = tiltaksvariant)
        }
    }

    fun offentligTransportReiseTilSamling(
        fom: LocalDate,
        tom: LocalDate,
        reiseId: ReiseId = dummyReiseId,
        utgifterOffentligTransport: BigDecimal = 40.toBigDecimal(),
        hentAktivitet: (List<VilkårperiodeDto>) -> VilkårperiodeDto? = { null },
    ) {
        dtoer += { _, _, aktiviteter ->
            lagreReiseTilSamlingDto(
                fom = fom,
                tom = tom,
                reiseId = reiseId,
                utgifterOffentligTransport = utgifterOffentligTransport,
                aktivitet = hentAktivitet(aktiviteter),
            )
        }
    }

    fun privatBilReiseTilSamling(
        fom: LocalDate,
        tom: LocalDate,
        reiseId: ReiseId = ReiseId.random(),
        reiseavstand: BigDecimal = 40.toBigDecimal(),
    ) {
        dtoer += { _, _, _ ->
            lagrePrivatBilReiseTilSamlingDto(
                fom = fom,
                tom = tom,
                reiseId = reiseId,
                reiseavstand = reiseavstand,
            )
        }
    }

    fun privatBil(
        fom: LocalDate,
        tom: LocalDate,
        totalReiseavstand: BigDecimal = BigDecimal(20),
        delperioder: List<FaktaDelperiodePrivatBilDto>,
        hentAktivitetId: (List<VilkårperiodeDto>) -> VilkårperiodeGlobalId = { it.single().globalId },
    ) {
        dtoer += { _, _, aktiviteter ->
            lagreDagligReisePrivatBilDto(
                fom = fom,
                tom = tom,
                reiseId = ReiseId.random(),
                totalReiseavstand = totalReiseavstand,
                delperioder = delperioder,
                aktivitetId = hentAktivitetId(aktiviteter),
            )
        }
    }

    fun privatBil(
        fom: LocalDate,
        tom: LocalDate,
        totalReiseavstand: BigDecimal = BigDecimal(20),
        reisedagerPerUke: Int = 5,
        hentAktivitetId: (List<VilkårperiodeDto>) -> VilkårperiodeGlobalId = { it.single().globalId },
    ) {
        dtoer += { _, _, aktiviteter ->
            lagreDagligReisePrivatBilDto(
                fom = fom,
                tom = tom,
                reiseId = ReiseId.random(),
                totalReiseavstand = totalReiseavstand,
                delperioder =
                    listOf(
                        FaktaDelperiodePrivatBilDto(
                            fom = fom,
                            tom = tom,
                            reisedagerPerUke = reisedagerPerUke,
                            bompengerPerDag = null,
                            fergekostnadPerDag = null,
                            skalBehandlesManuelt = false,
                            begrunnelseManuellBehandling = null,
                        ),
                    ),
                aktivitetId = hentAktivitetId(aktiviteter),
            )
        }
    }

    fun løpendeutgifterEnBolig(
        fom: LocalDate,
        tom: LocalDate,
        utgift: Int = 10000,
    ) {
        add { behandlingId, _ ->
            OpprettVilkårDto(
                fom = fom,
                tom = tom,
                behandlingId = behandlingId,
                vilkårType = VilkårType.LØPENDE_UTGIFTER_EN_BOLIG,
                delvilkårsett = oppfylteDelvilkårLøpendeUtgifterEnBolig().map { it.tilDto() },
                barnId = null,
                utgift = utgift,
                erFremtidigUtgift = false,
                offentligTransport = null,
                boutgifterEnBolig = BoutgifterEnBoligDto(utgiftHjemsted = 0, utgiftAktivitetssted = utgift),
            )
        }
    }

    fun passBarn(
        fom: YearMonth,
        tom: YearMonth,
        utgift: Int,
    ) {
        add { behandlingId, barnIder ->
            OpprettVilkårDto(
                vilkårType = VilkårType.PASS_BARN,
                barnId = barnIder.first(),
                behandlingId = behandlingId,
                delvilkårsett = oppfylteDelvilkårPassBarnDto(),
                fom = fom.atDay(1),
                tom = tom.atEndOfMonth(),
                utgift = utgift,
                erFremtidigUtgift = false,
                offentligTransport = null,
            )
        }
    }

    fun paraplyvilkår(
        fom: LocalDate,
        tom: LocalDate,
        antallHjemreiser: Int,
        antallHjemreiserKommentar: String,
        hentAktivitetId: (List<VilkårperiodeDto>) -> VilkårperiodeGlobalId = { it.single().globalId },
        svar: Map<RegelId, SvarOgBegrunnelseDto> = ROAHTestUtil.oppfylteSvarMidlertidigBostedDto(),
        block: OpprettROAHReiserDsl.() -> Unit,
    ) {
        val reiser = OpprettROAHReiserDsl().apply(block)
        paraplyer += { aktiviteter ->
            val aktivitetId = hentAktivitetId(aktiviteter)
            ROAHParaplyTestdata(
                lagreParaply =
                    LagreVilkårMidlertidigBostedDto(
                        fom = fom,
                        tom = tom,
                        aktivitetId = aktivitetId,
                        svar = svar,
                        fakta =
                            FaktaMidlertidigBostedDto(
                                fraAdresse = "Adresse 1",
                                tilAdresse = "Adresse 2",
                                antallHjemreiserOrdinærKvote = antallHjemreiser,
                                begrunnelseAntallHjemreiser = antallHjemreiserKommentar,
                            ),
                    ),
                reiser = reiser.build(aktivitetId),
            )
        }
    }

    internal fun buildParaplyer(aktiviteter: List<VilkårperiodeDto>) = paraplyer.map { it(aktiviteter) }

    fun add(block: (BehandlingId, Collection<BarnId>) -> LagreVilkår) {
        dtoer += { behandlingId, barnIder, _ -> block(behandlingId, barnIder) }
    }

    fun add(lagreVilkår: Collection<(BehandlingId, Collection<BarnId>) -> LagreVilkår>) {
        lagreVilkår.forEach { add(it) }
    }

    fun build(
        behandlingId: BehandlingId,
        barnIder: Collection<BarnId>,
        aktiviteter: List<VilkårperiodeDto> = emptyList(),
    ) = dtoer.map { it(behandlingId, barnIder, aktiviteter) }
}

internal data class ROAHParaplyTestdata(
    val lagreParaply: LagreVilkårMidlertidigBostedDto,
    private val reiser: List<(VilkårGlobalId) -> LagreVilkårROAHReiseDto>,
) {
    fun buildReiser(parentVilkår: VilkårGlobalId) = reiser.map { it(parentVilkår) }
}

@BehandlingTestdataDslMarker
class OpprettROAHReiserDsl {
    private val dtoer = mutableListOf<(VilkårperiodeGlobalId, VilkårGlobalId) -> LagreVilkårROAHReiseDto>()

    fun offentligTransportReiseOppstartAvslutningHjemreise(
        fom: LocalDate,
        tom: LocalDate? = null,
        typeReiseformål: TypeReiseformål = TypeReiseformål.OPPSTART,
        svar: Map<RegelId, SvarOgBegrunnelseDto> =
            when (typeReiseformål) {
                TypeReiseformål.HJEMREISE -> ROAHTestUtil.oppfylteSvarHjemreiseOffentligTransportDto()
                TypeReiseformål.OPPSTART, TypeReiseformål.AVSLUTNING ->
                    ROAHTestUtil.oppfylteSvarOppstartAvslutningOffentligTransportDto()
            },
    ) {
        dtoer += { aktivitetId, parentVilkår ->
            lagreReiseOppstartAvslutningHjemreiseDto(
                fom = fom,
                tom = tom,
                typeReiseformål = typeReiseformål,
                svar = svar,
                parentVilkår = parentVilkår,
            )
        }
    }

    internal fun build(aktivitetId: VilkårperiodeGlobalId) =
        dtoer.map { buildReise -> { parentVilkår: VilkårGlobalId -> buildReise(aktivitetId, parentVilkår) } }
}
