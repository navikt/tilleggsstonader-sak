package no.nav.tilleggsstonader.sak.interntVedtak

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.felles.gjelderReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.barn.BarnService
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.FaktaGrunnlagService
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.GrunnlagBarn
import no.nav.tilleggsstonader.sak.opplysninger.søknad.SøknadService
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.boutgifter.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.domain.RammevedtakPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.oppsummerReise
import no.nav.tilleggsstonader.sak.vedtak.domain.Avslag
import no.nav.tilleggsstonader.sak.vedtak.domain.AvslagBoutgifter
import no.nav.tilleggsstonader.sak.vedtak.domain.AvslagDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.AvslagFlytting
import no.nav.tilleggsstonader.sak.vedtak.domain.AvslagLæremidler
import no.nav.tilleggsstonader.sak.vedtak.domain.AvslagPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.domain.AvslagReiseTilSamling
import no.nav.tilleggsstonader.sak.vedtak.domain.Innvilgelse
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseBoutgifter
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørFlytting
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseFlytting
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseLæremidler
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelsePassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseReiseTilSamling
import no.nav.tilleggsstonader.sak.vedtak.domain.Opphør
import no.nav.tilleggsstonader.sak.vedtak.domain.OpphørBoutgifter
import no.nav.tilleggsstonader.sak.vedtak.domain.OpphørDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.OpphørFlytting
import no.nav.tilleggsstonader.sak.vedtak.domain.OpphørLæremidler
import no.nav.tilleggsstonader.sak.vedtak.domain.OpphørPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.domain.OpphørReiseTilSamling
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtak
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtakBoutgifter
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtakDagligReise
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtakFlytting
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtakLæremidler
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtakPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtakReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtakReiseTilSamling
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtaksperiode
import no.nav.tilleggsstonader.sak.vedtak.flytting.domain.BeregningsresultatFlytting
import no.nav.tilleggsstonader.sak.vedtak.læremidler.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.reiseTilSamling.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.TotrinnskontrollService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.VilkårDagligReiseMapper.mapTilVilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Delvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReiseOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReisePrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaDagligReiseUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaFlytteSelv
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaFlyttebyrå
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaFlyttingUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaLøpendeUtgifterEnBolig
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingDrosje
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseTilSamlingUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseArbeidVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.ROAHVilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.tilVilkårType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.tilFaktaOgVurderingDto
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class InterntVedtakService(
    private val behandlingService: BehandlingService,
    private val barnService: BarnService,
    private val faktaGrunnlagService: FaktaGrunnlagService,
    private val totrinnskontrollService: TotrinnskontrollService,
    private val vilkårperiodeService: VilkårperiodeService,
    private val søknadService: SøknadService,
    private val vilkårService: VilkårService,
    private val roahVilkårService: ROAHVilkårService,
    private val vedtakService: VedtakService,
) {
    fun lagInterntVedtak(behandlingId: BehandlingId): InterntVedtak {
        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        validerStønadstype(behandling.stønadstype)
        val vilkårsperioder = vilkårperiodeService.hentVilkårperioder(behandling.id)
        val vedtak = vedtakService.hentVedtak(behandling.id)

        val grunnlag = faktaGrunnlagService.hentGrunnlagsdata(behandling.id)
        val behandlingbarn = mapBarnPåBarnId(behandling.id, grunnlag.personopplysninger.barn)

        val vilkår = vilkårService.hentVilkår(behandling.id)

        return InterntVedtak(
            behandling = mapBehandlingsinformasjon(behandling),
            søknad = mapSøknadsinformasjon(behandling),
            målgrupper = mapVilkårperioder(vilkårsperioder.målgrupper),
            aktiviteter = mapVilkårperioder(vilkårsperioder.aktiviteter),
            vedtaksperioder = mapVedtaksperioder(vedtak),
            vilkår = mapVilkår(vilkår, behandlingbarn),
            vedtak = mapVedtak(vedtak),
            beregningsresultat = mapBeregningsresultatForStønadstype(vedtak, vilkår),
            rammevedtakPrivatBil = mapRammevedtakPrivatBil(vedtak),
            roahVilkår = hentOgMapROAHVilkår(behandling),
        )
    }

    private fun mapBeregningsresultatForStønadstype(
        vedtak: Vedtak?,
        vilkår: List<Vilkår>,
    ): BeregningsresultatInterntVedtakDto? =
        vedtak?.data?.let { data ->
            when (data) {
                is InnvilgelsePassAvBarn ->
                    BeregningsresultatInterntVedtakDto(
                        tilsynBarn = data.beregningsresultat.tilDto(beregningsplan = data.beregningsplan).perioder,
                    )

                is InnvilgelseLæremidler ->
                    BeregningsresultatInterntVedtakDto(
                        læremidler = data.beregningsresultat.tilDto(beregningsplan = data.beregningsplan).perioder,
                    )

                is InnvilgelseBoutgifter ->
                    BeregningsresultatInterntVedtakDto(
                        boutgifter = data.beregningsresultat.tilDto(beregningsplan = data.beregningsplan).perioder,
                    )

                is InnvilgelseDagligReise -> {
                    val vilkårDagligReise =
                        vilkår
                            .filter { it.type == VilkårType.DAGLIG_REISE }
                            .map { it.mapTilVilkårDagligReise() }
                    val beregningsresultat = data.beregningsresultat.tilDto(data.beregningsplan, vilkårDagligReise)
                    BeregningsresultatInterntVedtakDto(
                        dagligReise =
                            BeregningsresultatDagligReiseInterntVedtak(
                                offentligTransport = beregningsresultat.offentligTransport,
                                privatBil =
                                    data.hentRammevedtakMedBeregningsresultat().map { (beregningsresultatForReise, rammevedtakForReise) ->
                                        beregningsresultatForReise.oppsummerReise(rammevedtakForReise)
                                    },
                                beregningsplan = beregningsresultat.beregningsplan,
                                tidligsteEndring = beregningsresultat.tidligsteEndring,
                            ),
                    )
                }

                is InnvilgelseReiseTilSamling -> {
                    BeregningsresultatInterntVedtakDto(
                        reiseTilSamling = data.beregningsresultat.tilDto(data.beregningsplan),
                    )
                }

                is InnvilgelseEllerOpphørFlytting ->
                    BeregningsresultatInterntVedtakDto(
                        flytting = data.beregningsresultat.tilInterntVedtak(),
                    )

                is InnvilgelseReiseOppstartAvslutningHjemreise ->
                    BeregningsresultatInterntVedtakDto(
                        reiseOppstartAvslutningHjemreise =
                            data.beregningsresultat.tilDto(beregningsplan = data.beregningsplan),
                    )

                is Innvilgelse,
                -> error("Mangler mapping av beregningsresultat for ${data.type}")

                else -> null
            }
        }

    private fun mapBarnPåBarnId(
        behandlingId: BehandlingId,
        grunnlag: List<GrunnlagBarn>,
    ): Map<BarnId, GrunnlagBarn> {
        val behandlingbarn = barnService.finnBarnPåBehandling(behandlingId).associateBy { it.ident }
        return grunnlag.associateBy {
            val barn =
                behandlingbarn[it.ident] ?: error("Finner ikke barn med ident=${it.ident} på behandling=$behandlingId")
            barn.id
        }
    }

    private fun mapBehandlingsinformasjon(behandling: Saksbehandling): Behandlinginfo {
        val totrinnskontroll = totrinnskontrollService.hentTotrinnskontroll(behandling.id)
        val saksbehandler = totrinnskontroll?.saksbehandler ?: behandling.endretAv
        return Behandlinginfo(
            behandlingId = behandling.id,
            eksternFagsakId = behandling.eksternFagsakId,
            stønadstype = behandling.stønadstype,
            årsak = behandling.årsak,
            ident = behandling.ident,
            opprettetTidspunkt = behandling.opprettetTid,
            resultat = behandling.resultat,
            vedtakstidspunkt = behandling.vedtakstidspunkt ?: error("Finner ikke vedtakstidspunkt"),
            saksbehandler = saksbehandler,
            beslutter = totrinnskontroll?.beslutter,
        )
    }

    private fun mapSøknadsinformasjon(behandling: Saksbehandling): Søknadsinformasjon? {
        val søknad = søknadService.hentSøknadMetadata(behandling.id)
        return søknad?.let {
            Søknadsinformasjon(
                mottattTidspunkt = it.mottattTidspunkt,
            )
        }
    }

    private fun mapVilkårperioder(vilkårperioder: List<Vilkårperiode>): List<VilkårperiodeInterntVedtak> =
        vilkårperioder.map {
            VilkårperiodeInterntVedtak(
                type = it.type,
                fom = it.fom,
                tom = it.tom,
                faktaOgVurderinger = it.faktaOgVurdering.tilFaktaOgVurderingDto(),
                kilde = it.kilde,
                resultat = it.resultat,
                begrunnelse = it.begrunnelse,
                slettetKommentar = it.slettetKommentar,
                tiltaksvariant = it.tiltaksvariant?.beskrivelse,
            )
        }

    private fun mapVedtaksperioder(vedtak: Vedtak?): List<VedtaksperiodeInterntVedtak> =
        when (vedtak?.data) {
            is InnvilgelsePassAvBarn -> mapVedtaksperioder(vedtak.data.vedtaksperioder)
            is InnvilgelseLæremidler -> mapVedtaksperioder(vedtak.data.vedtaksperioder)
            is InnvilgelseBoutgifter -> mapVedtaksperioder(vedtak.data.vedtaksperioder)
            is InnvilgelseDagligReise -> mapVedtaksperioder(vedtak.data.vedtaksperioder)
            is InnvilgelseReiseTilSamling -> mapVedtaksperioder(vedtak.data.vedtaksperioder)
            is InnvilgelseReiseOppstartAvslutningHjemreise -> mapVedtaksperioder(vedtak.data.vedtaksperioder)
            is InnvilgelseEllerOpphørFlytting -> mapVedtaksperioder(vedtak.data.vedtaksperioder)
            is Avslag, is Opphør -> emptyList()
            else -> {
                error("Kan ikke mappe vedtaksperioder for type ${vedtak?.data?.javaClass?.simpleName}")
            }
        }

    private fun mapVedtaksperioder(vedtaksperioder: List<Vedtaksperiode>): List<VedtaksperiodeInterntVedtak> =
        vedtaksperioder.map {
            VedtaksperiodeInterntVedtak(
                målgruppe = it.målgruppe,
                aktivitet = it.aktivitet,
                fom = it.fom,
                tom = it.tom,
            )
        }

    private fun mapVilkår(
        vilkår: List<Vilkår>,
        behandlingBarn: Map<BarnId, GrunnlagBarn>,
    ): List<VilkårInterntVedtak> =
        vilkår
            .filterNot { it.type in VilkårROAHMapper.ROAH_VILKÅRSTYPER }
            .map { vilkår ->
                VilkårInterntVedtak(
                    type = vilkår.type,
                    resultat = vilkår.resultat,
                    fødselsdatoBarn = vilkår.barnId?.let { behandlingBarn.finnFødselsdato(it) },
                    delvilkår = vilkår.delvilkårsett.map { mapDelvilkår(it) },
                    fom = vilkår.fom,
                    tom = vilkår.tom,
                    utgift = vilkår.utgift,
                    slettetKommentar = vilkår.slettetKommentar,
                    fakta = mapVilkårFakta(vilkår.fakta),
                )
            }.sortedWith(compareBy<VilkårInterntVedtak> { it.type }.thenBy { it.fødselsdatoBarn }.thenBy { it.fom })

    private fun hentOgMapROAHVilkår(behandling: Saksbehandling): List<VilkårROAHInterntVedtak>? {
        if (!behandling.stønadstype.gjelderReiseOppstartAvslutningHjemreise()) {
            return null
        }
        return roahVilkårService.hentParaplyvilkår(behandlingId = behandling.id).map { it.tilVilkårROAHInterntVedtak() }
    }

    private fun VilkårMidlertidigBosted.tilVilkårROAHInterntVedtak(): VilkårROAHInterntVedtak =
        VilkårROAHInterntVedtak(
            midlertidigBosted = this.tilVilkårInterntVedtak(),
            reiser = this.reiser.map { it.tilVilkårInterntVedtak(this.aktivitetId) },
        )

    private fun VilkårMidlertidigBosted.tilVilkårInterntVedtak(): VilkårInterntVedtak =
        VilkårInterntVedtak(
            type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
            resultat = resultat,
            delvilkår = delvilkårsett.map { mapDelvilkår(it) },
            fødselsdatoBarn = null,
            fom = fom,
            tom = tom,
            utgift = null,
            slettetKommentar = slettetKommentar,
            fakta = mapVilkårFakta(fakta.mapTilVilkårFakta(aktivitetId)),
        )

    private fun VilkårReise.tilVilkårInterntVedtak(aktivitetId: VilkårperiodeGlobalId): VilkårInterntVedtak =
        VilkårInterntVedtak(
            type = fakta.typeReiseformål.tilVilkårType(),
            resultat = resultat,
            delvilkår = delvilkårsett.map { mapDelvilkår(it) },
            fødselsdatoBarn = null,
            fom = fom,
            tom = tom,
            utgift = null,
            slettetKommentar = slettetKommentar,
            fakta =
                mapVilkårFakta(
                    fakta.mapTilVilkårFakta(
                        reiseId = reiseId,
                        aktivitetId = aktivitetId,
                    ),
                ),
        )

    private fun mapDelvilkår(delvilkår: Delvilkår) =
        DelvilkårInterntVedtak(
            resultat = delvilkår.resultat,
            vurderinger =
                delvilkår.vurderinger.map { vurdering ->
                    VurderingInterntVedtak(
                        regel = vurdering.regelId.beskrivelse,
                        svar = vurdering.svar?.beskrivelse,
                        begrunnelse = vurdering.begrunnelse,
                    )
                },
        )

    private fun mapVedtak(vedtak: Vedtak?): VedtakInternt? =
        vedtak?.let {
            when (vedtak.data) {
                is VedtakPassAvBarn -> mapVedtakPassAvBarn(vedtak.data)

                is VedtakLæremidler -> mapVedtakLæremidler(vedtak.data)

                is VedtakBoutgifter -> mapVedtakBoutgifter(vedtak.data)

                is VedtakDagligReise -> mapVedtakDagligReise(vedtak.data)
                is VedtakReiseTilSamling -> mapVedtakReiseTilSamling(vedtak.data)
                is VedtakReiseOppstartAvslutningHjemreise -> mapVedtakReiseOppstartAvslutningHjemreise(vedtak.data)
                is VedtakFlytting -> mapVedtakFlytting(vedtak.data)
            }
        }

    private fun mapVedtakPassAvBarn(vedtak: VedtakPassAvBarn) =
        when (vedtak) {
            is InnvilgelsePassAvBarn -> VedtakInnvilgelseInternt(innvilgelseBegrunnelse = vedtak.begrunnelse)

            is AvslagPassAvBarn ->
                VedtakAvslagInternt(
                    årsakerAvslag = vedtak.årsaker,
                    avslagBegrunnelse = vedtak.begrunnelse,
                )

            is OpphørPassAvBarn ->
                VedtakOpphørInternt(
                    årsakerOpphør = vedtak.årsaker,
                    opphørBegrunnelse = vedtak.begrunnelse,
                )
        }

    private fun mapVedtakLæremidler(vedtak: VedtakLæremidler) =
        when (vedtak) {
            is InnvilgelseLæremidler -> VedtakInnvilgelseInternt(innvilgelseBegrunnelse = vedtak.begrunnelse)

            is AvslagLæremidler ->
                VedtakAvslagInternt(
                    årsakerAvslag = vedtak.årsaker,
                    avslagBegrunnelse = vedtak.begrunnelse,
                )

            is OpphørLæremidler ->
                VedtakOpphørInternt(
                    årsakerOpphør = vedtak.årsaker,
                    opphørBegrunnelse = vedtak.begrunnelse,
                )
        }

    private fun mapVedtakBoutgifter(vedtak: VedtakBoutgifter) =
        when (vedtak) {
            is InnvilgelseBoutgifter -> VedtakInnvilgelseInternt(innvilgelseBegrunnelse = vedtak.begrunnelse)

            is AvslagBoutgifter ->
                VedtakAvslagInternt(
                    årsakerAvslag = vedtak.årsaker,
                    avslagBegrunnelse = vedtak.begrunnelse,
                )

            is OpphørBoutgifter ->
                VedtakOpphørInternt(
                    årsakerOpphør = vedtak.årsaker,
                    opphørBegrunnelse = vedtak.begrunnelse,
                )
        }

    private fun mapVedtakDagligReise(vedtak: VedtakDagligReise) =
        when (vedtak) {
            is InnvilgelseDagligReise -> VedtakInnvilgelseInternt(innvilgelseBegrunnelse = vedtak.begrunnelse)
            is AvslagDagligReise ->
                VedtakAvslagInternt(
                    årsakerAvslag = vedtak.årsaker,
                    avslagBegrunnelse = vedtak.begrunnelse,
                )

            is OpphørDagligReise ->
                VedtakOpphørInternt(
                    årsakerOpphør = vedtak.årsaker,
                    opphørBegrunnelse = vedtak.begrunnelse,
                )
        }

    private fun mapVedtakReiseTilSamling(vedtak: VedtakReiseTilSamling) =
        when (vedtak) {
            is InnvilgelseReiseTilSamling -> VedtakInnvilgelseInternt(innvilgelseBegrunnelse = vedtak.begrunnelse)
            is AvslagReiseTilSamling ->
                VedtakAvslagInternt(
                    årsakerAvslag = vedtak.årsaker,
                    avslagBegrunnelse = vedtak.begrunnelse,
                )

            is OpphørReiseTilSamling ->
                VedtakOpphørInternt(
                    årsakerOpphør = vedtak.årsaker,
                    opphørBegrunnelse = vedtak.begrunnelse,
                )
        }

    private fun mapVedtakReiseOppstartAvslutningHjemreise(vedtak: VedtakReiseOppstartAvslutningHjemreise) =
        when (vedtak) {
            is InnvilgelseReiseOppstartAvslutningHjemreise ->
                VedtakInnvilgelseInternt(innvilgelseBegrunnelse = vedtak.begrunnelse)

            else -> error("Internt vedtak støtter ikke avslag eller opphør for reise oppstart, avslutning og hjemreise")
        }

    private fun mapVedtakFlytting(vedtak: VedtakFlytting) =
        when (vedtak) {
            is InnvilgelseFlytting -> VedtakInnvilgelseInternt(innvilgelseBegrunnelse = vedtak.begrunnelse)
            is AvslagFlytting ->
                VedtakAvslagInternt(
                    årsakerAvslag = vedtak.årsaker,
                    avslagBegrunnelse = vedtak.begrunnelse,
                )

            is OpphørFlytting ->
                VedtakOpphørInternt(
                    årsakerOpphør = vedtak.årsaker,
                    opphørBegrunnelse = vedtak.begrunnelse,
                )
        }

    private fun mapRammevedtakPrivatBil(vedtak: Vedtak?): RammevedtakPrivatBil? =
        vedtak?.let {
            when (vedtak.data) {
                is InnvilgelseDagligReise -> {
                    vedtak.data.rammevedtakPrivatBil
                }

                else -> null
            }
        }

    private fun BeregningsresultatFlytting.tilInterntVedtak() =
        BeregningsresultatFlyttingInterntVedtak(
            resultater =
                resultater.map {
                    BeregningsresultatFlyttevilkårInterntVedtak(
                        fraTidligereVedtak = it.fraTidligereVedtak,
                        fom = it.fom,
                        tom = it.tom,
                        grunnlag = it.grunnlag,
                        beløp = it.beløp,
                        målgruppe = it.målgruppe,
                    )
                },
        )

    private fun Map<BarnId, GrunnlagBarn>.finnFødselsdato(barnId: BarnId): LocalDate {
        val barn = this[barnId] ?: error("Finner ikke barn=$barnId")
        return barn.fødselsdato ?: error("Mangler fødselsdato for barn=$barnId")
    }

    private fun validerStønadstype(stønadstype: Stønadstype) {
        when (stønadstype) {
            Stønadstype.BARNETILSYN -> {}
            Stønadstype.LÆREMIDLER -> {}
            Stønadstype.BOUTGIFTER -> {}
            Stønadstype.DAGLIG_REISE_TSO -> {}
            Stønadstype.DAGLIG_REISE_TSR -> {}
            Stønadstype.REISE_TIL_SAMLING_TSO -> {}
            Stønadstype.REISE_TIL_SAMLING_TSR -> {}
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO -> {}
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR -> {}
            Stønadstype.FLYTTING_TSO -> {}
            Stønadstype.FLYTTING_TSR -> {}

            else -> error("Internt vedtak håndterer ikke stønadstype=$stønadstype ennå")
        }
    }

    private fun mapVilkårFakta(fakta: VilkårFakta?): VilkårFaktaInterntVedtak? =
        when (fakta) {
            is FaktaLøpendeUtgifterEnBolig ->
                VilkårFaktaLøpendeUtgifterEnBoligInterntVedtak(
                    utgiftHjemsted = fakta.utgiftHjemsted,
                    utgiftAktivitetssted = fakta.utgiftAktivitetssted,
                )

            is FaktaFlyttebyrå ->
                VilkårFaktaFlyttebyråInterntVedtak(
                    tilbud = fakta.tilbud,
                    dokumenterteUtgifter = fakta.dokumenterteUtgifter,
                    nødvendigUtgift = fakta.nødvendigUtgift,
                    adresse = fakta.adresse,
                )

            is FaktaFlytteSelv ->
                VilkårFaktaFlytteSelvInterntVedtak(
                    dokumenterteUtgifter = fakta.dokumenterteUtgifter,
                    avstandEnVei = fakta.avstandEnVei,
                    henger = fakta.henger,
                    leiebil = fakta.leiebil,
                    bompenger = fakta.bompenger,
                    ferge = fakta.ferge,
                    parkering = fakta.parkering,
                    annet = fakta.annet,
                    nødvendigUtgift = fakta.nødvendigUtgift,
                    adresse = fakta.adresse,
                )

            is FaktaFlyttingUbestemt -> VilkårFaktaFlyttingUbestemtInterntVedtak(adresse = fakta.adresse)
            is FaktaDagligReiseOffentligTransport ->
                VilkårFaktaOffentligTransportInterntVedtak(
                    reisedagerPerUke = fakta.reisedagerPerUke,
                    prisEnkelbillett = fakta.prisEnkelbillett,
                    prisSyvdagersbillett = fakta.prisSyvdagersbillett,
                    prisTrettidagersbillett = fakta.prisTrettidagersbillett,
                    reiseId = fakta.reiseId,
                    adresse = fakta.adresse,
                )

            is FaktaDagligReisePrivatBil ->
                VilkårFaktaPrivatBilInterntVedtak(
                    reiseId = fakta.reiseId,
                    totalReiseavstand = fakta.totalReiseavstand,
                    faktaDelperioder = fakta.faktaDelperioder,
                    adresse = fakta.adresse,
                )

            is FaktaDagligReiseUbestemt ->
                VilkårReiseFaktaUbestemtInterntVedtak(
                    reiseId = fakta.reiseId,
                    adresse = fakta.adresse,
                )

            is FaktaDagligReisePiggdekk ->
                VilkårFaktaDagligReisePiggdekkInterntVedtak(
                    vurderingBilligsteOblat = fakta.vurderingBilligsteOblat,
                    typeOblat = fakta.typeOblat,
                    beløp = fakta.beløp,
                )

            is FaktaReiseTilSamlingOffentligTransport ->
                VilkårFaktaReiseTilSamlingOffentligTransportInterntVedtak(
                    reiseId = fakta.reiseId,
                    adresse = fakta.adresse,
                    nødvendigUtgift = fakta.nødvendigUtgift,
                    utgifterOffentligTransport = fakta.utgifterOffentligTransport,
                    begrunnelse = fakta.begrunnelse,
                    aktivitetId = fakta.aktivitetId,
                )

            is FaktaReiseTilSamlingDrosje ->
                VilkårFaktaReiseTilSamlingDrosjeInterntVedtak(
                    reiseId = fakta.reiseId,
                    adresse = fakta.adresse,
                    nødvendigUtgift = fakta.nødvendigUtgift,
                    utgifterDrosje = fakta.utgifterDrosje,
                    begrunnelse = fakta.begrunnelse,
                    aktivitetId = fakta.aktivitetId,
                )

            is FaktaReiseTilSamlingPrivatBil ->
                VilkårFaktaReiseTilSamlingPrivatBilInterntVedtak(
                    reiseId = fakta.reiseId,
                    adresse = fakta.adresse,
                    nødvendigUtgift = fakta.nødvendigUtgift,
                    begrunnelse = fakta.begrunnelse,
                    bompenger = fakta.bompenger,
                    fergekostnad = fakta.fergekostnad,
                    parkering = fakta.parkering,
                    piggdekkavgift = fakta.piggdekkavgift,
                    reiseAvstand = fakta.reiseavstand,
                    aktivitetId = fakta.aktivitetId,
                )

            is FaktaReiseTilSamlingUbestemt ->
                VilkårFaktaReiseTilSamlingUbestemtInterntVedtak(
                    reiseId = fakta.reiseId,
                    adresse = fakta.adresse,
                )

            is FaktaROAHOffentligTransport ->
                VilkårFaktaROAHOffentligTransportInterntVedtak(
                    reiseId = fakta.reiseId,
                    aktivitetId = fakta.aktivitetId,
                    typeReiseformål = fakta.typeReiseformål,
                    nødvendigUtgift = fakta.nødvendigUtgift,
                    utgifterOffentligTransport = fakta.utgifterOffentligTransport,
                    begrunnelse = fakta.begrunnelse,
                )

            is FaktaROAHPrivatBil ->
                VilkårFaktaROAHPrivatBilInterntVedtak(
                    reiseId = fakta.reiseId,
                    aktivitetId = fakta.aktivitetId,
                    typeReiseformål = fakta.typeReiseformål,
                    nødvendigUtgift = fakta.nødvendigUtgift,
                    reiseavstand = fakta.reiseavstand,
                    bompenger = fakta.bompenger,
                    fergekostnad = fakta.fergekostnad,
                    parkering = fakta.parkering,
                    piggdekkavgift = fakta.piggdekkavgift,
                    begrunnelse = fakta.begrunnelse,
                )

            is FaktaROAHUbestemt ->
                VilkårFaktaROAHUbestemtInterntVedtak(
                    reiseId = fakta.reiseId,
                    aktivitetId = fakta.aktivitetId,
                    typeReiseformål = fakta.typeReiseformål,
                )

            is FaktaROAHMidlertidigBosted ->
                VilkårFaktaROAHMidlertidigBostedInterntVedtak(
                    aktivitetId = fakta.aktivitetId,
                    fraAdresse = fakta.fraAdresse,
                    tilAdresse = fakta.tilAdresse,
                    antallHjemreiserOrdinærKvote = fakta.antallHjemreiserOrdinærKvote,
                    begrunnelseAntallHjemreiser = fakta.begrunnelseAntallHjemreiser,
                )

            is ReiseArbeidVilkårFakta ->
                error("Internt vedtak støtter ikke reise til arbeid")

            null -> null
        }
}
