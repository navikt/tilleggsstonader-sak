package no.nav.tilleggsstonader.sak.behandling.oppsummering

import no.nav.tilleggsstonader.kontrakter.felles.gjelderReiseOppstartAvslutningHjemreise
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.Avslag
import no.nav.tilleggsstonader.sak.vedtak.domain.Innvilgelse
import no.nav.tilleggsstonader.sak.vedtak.domain.Opphør
import no.nav.tilleggsstonader.sak.vedtak.domain.Vedtak
import no.nav.tilleggsstonader.sak.vedtak.dto.tilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårUtil.slåSammenSammenhengende
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.ROAHVilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperiode
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class BehandlingOppsummeringService(
    private val behandlingService: BehandlingService,
    private val vilkårperiodeService: VilkårperiodeService,
    private val vilkårService: VilkårService,
    private val roahVilkårService: ROAHVilkårService,
    private val vedtakService: VedtakService,
) {
    fun hentBehandlingOppsummering(behandlingId: BehandlingId): BehandlingOppsummeringDto {
        val vilkårperioder = vilkårperiodeService.hentVilkårperioder(behandlingId)
        val vedtak = vedtakService.hentVedtak(behandlingId)

        // TODO - ble tidligere kuttet med revurderFra som nå er fjernet. Gjør at man ikke får kuttet før man har lagret vedtak
        return BehandlingOppsummeringDto(
            aktiviteter = vilkårperioder.aktiviteter.oppsummer(vedtak?.tidligsteEndring),
            målgrupper = vilkårperioder.målgrupper.oppsummer(vedtak?.tidligsteEndring),
            vilkår = oppsummerStønadsvilkår(behandlingId, vedtak?.tidligsteEndring),
            vedtak = oppsummerVedtak(vedtak),
        )
    }

    /**
     * Slår sammen vilkårperioder med likt resultat og samme type, dersom de overlapper.
     */
    private fun List<Vilkårperiode>.oppsummer(tidligsteEndring: LocalDate?): List<OppsummertVilkårperiode> =
        this
            .map { it.tilOppsummertVilkårperiode() }
            .sortedBy { it.fom }
            .filter { tomLikEllerEtterDatoForTidligsteEndring(tidligsteEndring = tidligsteEndring, tom = it.tom) }

    private fun oppsummerStønadsvilkår(
        behandlingId: BehandlingId,
        tidligsteEndring: LocalDate?,
    ): List<Stønadsvilkår> {
        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        if (behandling.stønadstype.gjelderReiseOppstartAvslutningHjemreise()) {
            return oppsummerStønadsvilkårROAH(behandlingId = behandlingId, tidligsteEndring = tidligsteEndring)
        }
        val vilkår = vilkårService.hentVilkår(behandlingId)

        // Tar kun med vilkår som overlapper eller er etter tidligsteEndring
        val relevanteVilkårIRevurdering =
            vilkår.filter { tomLikEllerEtterDatoForTidligsteEndring(tidligsteEndring = tidligsteEndring, tom = it.tom) }

        val relevanteVilkårMedPeriode = relevanteVilkårIRevurdering.filter { it.fom != null && it.tom != null }
        val (vilkårMedParent, vilkårUtenParent) = relevanteVilkårMedPeriode.partition { it.parentVilkår != null }
        val vilkårMedParentPerParent = vilkårMedParent.groupBy { it.parentVilkår }

        // Lager en map per type slik at sammenhendende vilkår kan slås sammen ved like verdier
        // Grupperes også på barnId slik at PASS_BARN vilkår ikke slås sammen på tvers av barn.
        val mapPerTypeOgBarnId =
            vilkårUtenParent
                .groupBy { it.type to it.barnId }

        return mapPerTypeOgBarnId.map {
            Stønadsvilkår(
                type = it.key.first,
                barnId = it.key.second,
                vilkår =
                    it.value
                        .slåSammenSammenhengende()
                        .map { vilkår ->
                            vilkår.tilOppsummertVilkår(undervilkår = vilkårMedParentPerParent[vilkår.globalId].orEmpty())
                        },
            )
        }
    }

    /** Oppsummerer paraplyvilkårene med reisene som undervilkår. */
    private fun oppsummerStønadsvilkårROAH(
        behandlingId: BehandlingId,
        tidligsteEndring: LocalDate?,
    ): List<Stønadsvilkår> {
        val paraplyvilkår = roahVilkårService.hentParaplyvilkår(behandlingId)
        val relevanteVilkårIRevurdering =
            paraplyvilkår.filter {
                tomLikEllerEtterDatoForTidligsteEndring(
                    tidligsteEndring = tidligsteEndring,
                    tom = it.tom,
                )
            }
        if (relevanteVilkårIRevurdering.isEmpty()) return emptyList()

        return listOf(
            Stønadsvilkår(
                type = VilkårType.ROAH_MIDLERTIDIG_BOSTED_PERIODE,
                barnId = null,
                vilkår =
                    relevanteVilkårIRevurdering.map { paraply ->
                        OppsummertVilkår(
                            id = paraply.id,
                            fom = paraply.fom,
                            tom = paraply.tom,
                            resultat = paraply.resultat,
                            utgift = null,
                            typeFakta = TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_MIDLERTIDIG_BOSTED,
                            typeReiseformål = null,
                            undervilkår =
                                paraply.reiser
                                    .filter {
                                        tomLikEllerEtterDatoForTidligsteEndring(
                                            tidligsteEndring = tidligsteEndring,
                                            tom = it.tom,
                                        )
                                    }.sortedBy { it.fom }
                                    .map { reise -> reise.tilOppsummertVilkår() },
                        )
                    },
            ),
        )
    }

    private fun VilkårReise.tilOppsummertVilkår() =
        OppsummertVilkår(
            id = id,
            fom = fom,
            tom = tom,
            resultat = resultat,
            utgift = null,
            typeFakta =
                when (fakta) {
                    is FaktaOffentligTransport -> TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_OFFENTLIG_TRANSPORT
                    is FaktaPrivatBil -> TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_PRIVAT_BIL
                    is FaktaUbestemtType -> TypeVilkårFakta.REISE_OPPSTART_AVSLUTNING_HJEMREISE_UBESTEMT
                },
            typeReiseformål = fakta.typeReiseformål,
            undervilkår = emptyList(),
        )

    private fun oppsummerVedtak(vedtak: Vedtak?): OppsummertVedtak? =
        vedtak?.data?.let { data ->
            when (data) {
                is Avslag -> OppsummertVedtakAvslag(årsaker = data.årsaker)

                is Innvilgelse -> {
                    OppsummertVedtakInnvilgelse(
                        vedtaksperioder = data.vedtaksperioder.tilDto(),
                    )
                }

                is Opphør ->
                    OppsummertVedtakOpphør(
                        årsaker = data.årsaker,
                        opphørsdato = vedtak.opphørsdato!!,
                    )
            }
        }

    private fun tomLikEllerEtterDatoForTidligsteEndring(
        tidligsteEndring: LocalDate?,
        tom: LocalDate?,
    ): Boolean {
        if (tidligsteEndring == null || tom == null) {
            return true
        }
        return tidligsteEndring <= tom
    }
}
