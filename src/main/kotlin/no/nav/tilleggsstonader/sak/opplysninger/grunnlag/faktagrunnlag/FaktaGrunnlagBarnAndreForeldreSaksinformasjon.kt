package no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag

import com.fasterxml.jackson.annotation.JsonInclude
import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.mergeSammenhengende
import no.nav.tilleggsstonader.kontrakter.felles.overlapperEllerPåfølgesAv
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.GeneriskFaktaGrunnlag
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørPassAvBarn
import java.time.LocalDate

/**
 *
 * For å kunne vilkårsvurdere "Mottar annen foreldre stønad til barnet", viser vi i frontend om andre
 * foreldre mottar stønad til barnet. Ettersom dette er info saksbehandler bruker til å vilkårsvurdere,
 * er vi pliktet til å lagre det ned for etterlevelse.
 *
 * @param andreForeldre gjelder andre foreldre som denne saken ikke gjelder.
 * Dvs hvis denne saken gjelder mor vil annenForelder inneholde FAR
 */
data class FaktaGrunnlagBarnAndreForeldreSaksinformasjon(
    val identBarn: String,
    val andreForeldre: List<FaktaGrunnlagAnnenForelderSaksinformasjon>,
) : FaktaGrunnlagData {
    override val type: TypeFaktaGrunnlag = TypeFaktaGrunnlag.BARN_ANDRE_FORELDRE_SAKSINFORMASJON
}

/**
 * @param ident ident på annen forelder
 * @param harBehandlingUnderArbeid har behandling under arbeid når grunnlag blir opprettet
 * @param vedtaksperioderBarn barn som finnes på denne behandlingen som også finnes på en annan sak
 */
data class FaktaGrunnlagAnnenForelderSaksinformasjon(
    val ident: String,
    val harBehandlingUnderArbeid: Boolean,
    val vedtaksperioderBarn: List<Datoperiode>,
    @get:JsonInclude(JsonInclude.Include.NON_NULL)
    val barnetilsynEF: BarnetilsynEF? = null,
)

data class BarnetilsynEF(
    val perioder: List<PeriodeBarnetilsynEF>,
    val hentetFom: LocalDate,
    val hentetTom: LocalDate,
)

data class PeriodeBarnetilsynEF(
    val fom: LocalDate,
    val tom: LocalDate?,
)

private typealias IdentBarn = String
private typealias IdentAnnenForelder = String

/**
 * Hjelpeklasse for å mappe informasjon om forelder til
 * [FaktaGrunnlagBarnAndreForeldreSaksinformasjon] og [FaktaGrunnlagAnnenForelderSaksinformasjon]
 */
data class BehandlingsinformasjonAnnenForelder(
    val identForelder: IdentAnnenForelder,
    val finnesIkkeFerdigstiltBehandling: Boolean,
    val iverksattBehandling: IverksattBehandlingForelder?,
) {
    class IverksattBehandlingForelder(
        private val barnFraTidligereVedtak: Map<BarnId, IdentBarn>,
        private val tidligereVedtak: InnvilgelseEllerOpphørPassAvBarn,
    ) {
        val perioderPerBarnIdent: Map<IdentBarn, List<Datoperiode>> by lazy {
            val perioderForBarn: MutableMap<BarnId, MutableList<Datoperiode>> = mutableMapOf()
            tidligereVedtak.beregningsresultat.perioder
                .forEach { perioder ->

                    perioder.grunnlag.vedtaksperiodeGrunnlag.forEach { vedtaksperiode ->
                        val fom = vedtaksperiode.vedtaksperiode.fom
                        val tom = vedtaksperiode.vedtaksperiode.tom
                        perioder.grunnlag.utgifter.forEach { utgift ->
                            perioderForBarn
                                .getOrPut(utgift.barnId) { mutableListOf() }
                                .add(Datoperiode(fom = fom, tom = tom))
                        }
                    }
                }

            /*
            perioderForBarn inneholder alle perioder for barn som har hatt utgifter i tidligere vedtak.
            Hvis forrige vedtak er en revurdering, kan det være at det er flere barnId som peker på samme barnIdent,
            da man ved en revurdering kopierer fra forrige vedtak.
             */
            perioderForBarn
                .map { barnFraTidligereVedtak.getValue(it.key) to it.value }
                .groupBy { it.first }
                .mapValues { (_, pairs: List<Pair<IdentBarn, MutableList<Datoperiode>>>) ->
                    pairs
                        .flatMap { it.second }
                        .sorted()
                        .mergeSammenhengende { d1, d2 -> d1.overlapperEllerPåfølgesAv(d2) }
                }
        }
    }
}

object FaktaGrunnlagBarnAndreForeldreSaksinformasjonMapper {
    fun mapBarnAndreForeldreSaksinformasjon(
        behandlingId: BehandlingId,
        barnAnnenForelder: Map<IdentBarn, List<IdentAnnenForelder>>,
        behandlingsinformasjonAnnenForelder: List<BehandlingsinformasjonAnnenForelder>,
        barnetilsynEF: Map<IdentAnnenForelder, BarnetilsynEF> = emptyMap(),
    ): List<GeneriskFaktaGrunnlag<FaktaGrunnlagBarnAndreForeldreSaksinformasjon>> {
        val behandlingsinformasjon = behandlingsinformasjonAnnenForelder.associateBy { it.identForelder }
        return barnAnnenForelder
            .mapBarnForelderInformasjon(behandlingsinformasjon, barnetilsynEF)
            .map { (identBarn, barnForelderInformasjon) ->
                mapFaktaGrunnlag(behandlingId, identBarn, barnForelderInformasjon)
            }
    }

    private fun Map<IdentBarn, List<IdentAnnenForelder>>.mapBarnForelderInformasjon(
        behandlingsinformasjonAnnenForelder: Map<String, BehandlingsinformasjonAnnenForelder>,
        barnetilsynEF: Map<IdentAnnenForelder, BarnetilsynEF>,
    ) = this.mapValues { (identBarn, identerAnnenForelder) ->
        identerAnnenForelder.map { identAnnenForelder ->
            val forelderInformasjon = behandlingsinformasjonAnnenForelder[identAnnenForelder]
            BarnForelderInformasjon(
                identForelder = identAnnenForelder,
                finnesIkkeFerdigstiltBehandling = forelderInformasjon?.finnesIkkeFerdigstiltBehandling ?: false,
                vedtaksperioderBarn =
                    forelderInformasjon?.iverksattBehandling?.perioderPerBarnIdent?.get(identBarn)
                        ?: emptyList(),
                barnetilsynEF = barnetilsynEF[identAnnenForelder],
            )
        }
    }

    private fun mapFaktaGrunnlag(
        behandlingId: BehandlingId,
        identBarn: IdentBarn,
        barnForelderInformasjon: List<BarnForelderInformasjon>,
    ) = GeneriskFaktaGrunnlag(
        behandlingId = behandlingId,
        type = TypeFaktaGrunnlag.BARN_ANDRE_FORELDRE_SAKSINFORMASJON,
        typeId = identBarn,
        data = faktaGrunnlagBarnAnnenForelder(identBarn, barnForelderInformasjon),
    )

    private fun faktaGrunnlagBarnAnnenForelder(
        identBarn: IdentBarn,
        barnForelderInformasjon: List<BarnForelderInformasjon>,
    ) = FaktaGrunnlagBarnAndreForeldreSaksinformasjon(
        identBarn = identBarn,
        andreForeldre =
            barnForelderInformasjon.map {
                FaktaGrunnlagAnnenForelderSaksinformasjon(
                    ident = it.identForelder,
                    harBehandlingUnderArbeid = it.finnesIkkeFerdigstiltBehandling,
                    vedtaksperioderBarn = it.vedtaksperioderBarn,
                    barnetilsynEF = it.barnetilsynEF,
                )
            },
    )

    private data class BarnForelderInformasjon(
        val identForelder: String,
        val finnesIkkeFerdigstiltBehandling: Boolean,
        val vedtaksperioderBarn: List<Datoperiode>,
        val barnetilsynEF: BarnetilsynEF?,
    )
}
