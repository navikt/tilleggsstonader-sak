package no.nav.tilleggsstonader.sak.vedtak.forslag

import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.tidligsteendring.UtledTidligsteEndringService
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.ROAHVilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.aktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.målgruppe
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperioder
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ForeslåVedtaksperiodeServiceTest {
    private val behandlingService = mockk<BehandlingService>()
    private val vilkårperiodeService = mockk<VilkårperiodeService>()
    private val vilkårService = mockk<VilkårService>()
    private val roahVilkårService = mockk<ROAHVilkårService>()
    private val vedtakService = mockk<VedtakService>()
    private val utledTidligsteEndringService = mockk<UtledTidligsteEndringService>()

    private val service =
        ForeslåVedtaksperiodeService(
            behandlingService = behandlingService,
            vilkårperiodeService = vilkårperiodeService,
            vilkårService = vilkårService,
            roahVilkårService = roahVilkårService,
            vedtakService = vedtakService,
            utledTidligsteEndringService = utledTidligsteEndringService,
        )

    @Test
    fun `skal foreslå vedtaksperioder fra reisene og ikke fra paraplyvilkåret`() {
        val saksbehandling =
            saksbehandling(fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO))
        val behandlingId = saksbehandling.id

        val vilkårMidlertidigBosted =
            midlertidigBosted(
                behandlingId = behandlingId,
                resultat = Vilkårsresultat.OPPFYLT,
                fom = 1 januar 2026,
                tom = 31 mars 2026,
            )
        val førsteReise =
            reise(
                paraplyvilkåretsResultat = vilkårMidlertidigBosted.resultat,
                fom = 1 januar 2026,
                tom = 5 januar 2026,
            )
        val hjemreise =
            reise(
                paraplyvilkåretsResultat = vilkårMidlertidigBosted.resultat,
                fom = 1 mars 2026,
                tom = 3 mars 2026,
            )

        every { behandlingService.hentSaksbehandling(behandlingId) } returns saksbehandling
        every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns
            Vilkårperioder(
                målgrupper = listOf(målgruppe(fom = 1 januar 2026, tom = 31 mars 2026)),
                aktiviteter = listOf(aktivitet(fom = 1 januar 2026, tom = 31 mars 2026)),
            )
        every { roahVilkårService.hentParaplyvilkår(behandlingId) } returns
            listOf(vilkårMidlertidigBosted.copy(reiser = listOf(førsteReise, hjemreise)))
        every {
            utledTidligsteEndringService.utledTidligsteEndringIgnorerVedtaksperioder(behandlingId)
        } returns null

        val forslag = service.foreslåPerioder(behandlingId)

        assertThat(forslag.map { it.fom to it.tom }).containsExactly(
            (1 januar 2026) to (5 januar 2026),
            (1 mars 2026) to (3 mars 2026),
        )
    }

    @Test
    fun `skal bare foreslå reiser knyttet til oppfylt vilkår om midlertidig bosted`() {
        val saksbehandling =
            saksbehandling(fagsak = fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO))
        val behandlingId = saksbehandling.id
        val oppfyltBosted =
            midlertidigBosted(
                behandlingId = behandlingId,
                resultat = Vilkårsresultat.OPPFYLT,
                fom = 1 januar 2026,
                tom = 31 januar 2026,
            )
        val ikkeOppfyltBosted =
            midlertidigBosted(
                behandlingId = behandlingId,
                resultat = Vilkårsresultat.IKKE_OPPFYLT,
                fom = 1 mars 2026,
                tom = 31 mars 2026,
            )
        val reiserUnderOppfyltBosted =
            listOf(
                reise(
                    paraplyvilkåretsResultat = oppfyltBosted.resultat,
                    fom = 1 januar 2026,
                    tom = 3 januar 2026,
                ),
                reise(
                    paraplyvilkåretsResultat = oppfyltBosted.resultat,
                    fom = 20 januar 2026,
                    tom = 22 januar 2026,
                ),
            )
        val reiserUnderIkkeOppfyltBosted =
            listOf(
                reise(
                    paraplyvilkåretsResultat = ikkeOppfyltBosted.resultat,
                    fom = 1 mars 2026,
                    tom = 3 mars 2026,
                ),
                reise(
                    paraplyvilkåretsResultat = ikkeOppfyltBosted.resultat,
                    fom = 20 mars 2026,
                    tom = 22 mars 2026,
                ),
            )

        every { behandlingService.hentSaksbehandling(behandlingId) } returns saksbehandling
        every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns
            Vilkårperioder(
                målgrupper = listOf(målgruppe(fom = 1 januar 2026, tom = 31 mars 2026)),
                aktiviteter = listOf(aktivitet(fom = 1 januar 2026, tom = 31 mars 2026)),
            )
        every { roahVilkårService.hentParaplyvilkår(behandlingId) } returns
            listOf(
                oppfyltBosted.copy(reiser = reiserUnderOppfyltBosted),
                ikkeOppfyltBosted.copy(reiser = reiserUnderIkkeOppfyltBosted),
            )
        every {
            utledTidligsteEndringService.utledTidligsteEndringIgnorerVedtaksperioder(behandlingId)
        } returns null

        val forslag = service.foreslåPerioder(behandlingId)

        assertThat(forslag.map { it.fom to it.tom }).containsExactly(
            (1 januar 2026) to (3 januar 2026),
            (20 januar 2026) to (22 januar 2026),
        )
    }

    @Test
    fun `skal bare foreslå vedtaksperioder fra oppfylte vilkår for boutgifter`() {
        val saksbehandling = saksbehandling(fagsak = fagsak(stønadstype = Stønadstype.BOUTGIFTER))
        val behandlingId = saksbehandling.id
        val førsteOppfylteVilkår =
            vilkår(
                behandlingId = behandlingId,
                type = VilkårType.LØPENDE_UTGIFTER_EN_BOLIG,
                resultat = Vilkårsresultat.OPPFYLT,
                fom = 1 januar 2026,
                tom = 31 januar 2026,
            )
        val ikkeOppfyltVilkår =
            vilkår(
                behandlingId = behandlingId,
                type = VilkårType.LØPENDE_UTGIFTER_EN_BOLIG,
                resultat = Vilkårsresultat.IKKE_OPPFYLT,
                fom = 1 februar 2026,
                tom = 28 februar 2026,
            )
        val andreOppfylteVilkår =
            vilkår(
                behandlingId = behandlingId,
                type = VilkårType.LØPENDE_UTGIFTER_EN_BOLIG,
                resultat = Vilkårsresultat.OPPFYLT,
                fom = 1 mars 2026,
                tom = 31 mars 2026,
            )

        every { behandlingService.hentSaksbehandling(behandlingId) } returns saksbehandling
        every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns
            Vilkårperioder(
                målgrupper = listOf(målgruppe(fom = 1 januar 2026, tom = 31 mars 2026)),
                aktiviteter = listOf(aktivitet(fom = 1 januar 2026, tom = 31 mars 2026)),
            )
        every { vilkårService.hentVilkår(behandlingId) } returns
            listOf(førsteOppfylteVilkår, ikkeOppfyltVilkår, andreOppfylteVilkår)
        every {
            utledTidligsteEndringService.utledTidligsteEndringIgnorerVedtaksperioder(behandlingId)
        } returns null

        val forslag = service.foreslåPerioder(behandlingId)

        assertThat(forslag.map { it.fom to it.tom }).containsExactly(
            (1 januar 2026) to (31 januar 2026),
            (1 mars 2026) to (31 mars 2026),
        )
    }

    private fun midlertidigBosted(
        behandlingId: BehandlingId,
        resultat: Vilkårsresultat,
        fom: LocalDate,
        tom: LocalDate,
    ) = VilkårMidlertidigBosted(
        behandlingId = behandlingId,
        aktivitetId = VilkårperiodeGlobalId.random(),
        fom = fom,
        tom = tom,
        resultat = resultat,
        status = null,
        delvilkårsett = emptyList(),
        fakta =
            FaktaMidlertidigBosted(
                fraAdresse = "Fra",
                tilAdresse = "Til",
                antallHjemreiserOrdinærKvote = 2,
                begrunnelseAntallHjemreiser = "To hjemreiser",
            ),
    )

    private fun reise(
        paraplyvilkåretsResultat: Vilkårsresultat,
        fom: LocalDate,
        tom: LocalDate,
    ) = VilkårReise(
        reiseId = ReiseId.random(),
        fom = fom,
        tom = tom,
        egenVurdering = Vilkårsresultat.OPPFYLT,
        paraplyvilkåretsResultat = paraplyvilkåretsResultat,
        status = null,
        delvilkårsett = emptyList(),
        fakta = FaktaUbestemtType(typeReiseformål = TypeReiseformål.HJEMREISE),
    )
}
