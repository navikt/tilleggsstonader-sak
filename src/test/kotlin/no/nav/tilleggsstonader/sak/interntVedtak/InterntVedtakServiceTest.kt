package no.nav.tilleggsstonader.sak.interntVedtak

import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.barn.BarnService
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.interntVedtak.InterntVedtakTestdata.behandlingId
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.FaktaGrunnlagService
import no.nav.tilleggsstonader.sak.opplysninger.søknad.SøknadService
import no.nav.tilleggsstonader.sak.vedtak.Beregningsomfang
import no.nav.tilleggsstonader.sak.vedtak.Beregningsplan
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.læremidler.domain.Studienivå
import no.nav.tilleggsstonader.sak.vedtak.læremidler.dto.tilDto
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.BeregningsgrunnlagOffentligTransportDto
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.BeregningsgrunnlagPrivatBilDto
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.TotrinnskontrollService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.VilkårService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaLøpendeUtgifterEnBolig
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.NødvendigUtgift
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.VilkårROAHMapper.tilParaplyvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.KildeVilkårsperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.MålgruppeType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.ResultatDelvilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.AktivitetBoutgifterFaktaOgVurderingerDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.AktivitetDagligReiseTsoFaktaOgVurderingerDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.AktivitetLæremidlerFaktaOgVurderingerDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.AktivitetPassAvBarnFaktaOgVurderingerDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.AktivitetReiseOppstartAvslutningHjemreiseTsoFaktaOgVurderingerDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.AktivitetReiseOppstartAvslutningHjemreiseTsrFaktaOgVurderingerDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.MålgruppeFaktaOgVurderingerDto
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.math.BigDecimal

class InterntVedtakServiceTest {
    private val behandlingService = mockk<BehandlingService>()
    private val totrinnskontrollService = mockk<TotrinnskontrollService>()
    private val vilkårperiodeService = mockk<VilkårperiodeService>()
    private val søknadService = mockk<SøknadService>()
    private val faktaGrunnlagService = mockk<FaktaGrunnlagService>()
    private val barnService = mockk<BarnService>()
    private val vilkårService = mockk<VilkårService>()
    private val vedtakService = mockk<VedtakService>()

    val service =
        InterntVedtakService(
            behandlingService = behandlingService,
            totrinnskontrollService = totrinnskontrollService,
            vilkårperiodeService = vilkårperiodeService,
            søknadService = søknadService,
            faktaGrunnlagService = faktaGrunnlagService,
            barnService = barnService,
            vilkårService = vilkårService,
            vedtakService = vedtakService,
        )

    @BeforeEach
    fun setUp() {
        every { totrinnskontrollService.hentTotrinnskontroll(behandlingId) } returns InterntVedtakTestdata.totrinnskontroll
        every { søknadService.hentSøknadMetadata(behandlingId) } returns InterntVedtakTestdata.søknadMetadata
    }

    @Nested
    inner class PassAvBarn {
        @BeforeEach
        fun setUp() {
            every { behandlingService.hentSaksbehandling(behandlingId) } returns InterntVedtakTestdata.PassAvBarn.behandling
            every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns InterntVedtakTestdata.PassAvBarn.vilkårperioder
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns InterntVedtakTestdata.PassAvBarn.grunnlagsdata
            every { barnService.finnBarnPåBehandling(behandlingId) } returns InterntVedtakTestdata.PassAvBarn.behandlingBarn
            every { vilkårService.hentVilkår(behandlingId) } returns InterntVedtakTestdata.PassAvBarn.vilkår
            every { vedtakService.hentVedtak(behandlingId) } returns InterntVedtakTestdata.PassAvBarn.vedtak
        }

        @Test
        fun `behandlingsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            with(interntVedtak.behandling) {
                assertThat(behandlingId).isEqualTo(InterntVedtakTestdata.behandlingId)
                assertThat(eksternFagsakId).isEqualTo(1673L)
                assertThat(stønadstype).isEqualTo(Stønadstype.BARNETILSYN)
                assertThat(årsak).isEqualTo(InterntVedtakTestdata.PassAvBarn.behandling.årsak)
                assertThat(ident).isEqualTo(InterntVedtakTestdata.PassAvBarn.behandling.ident)
                assertThat(opprettetTidspunkt).isEqualTo(InterntVedtakTestdata.PassAvBarn.behandling.opprettetTid)
                assertThat(resultat).isEqualTo(InterntVedtakTestdata.PassAvBarn.behandling.resultat)
                assertThat(vedtakstidspunkt).isEqualTo(vedtakstidspunkt)
                assertThat(saksbehandler).isEqualTo("saksbehandler")
                assertThat(beslutter).isEqualTo("saksbeh2")
            }
        }

        @Test
        fun `søknadsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            assertThat(interntVedtak.søknad!!.mottattTidspunkt).isEqualTo(InterntVedtakTestdata.søknadMetadata.mottattTidspunkt)
        }

        @Test
        fun `målgruppefelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            assertThat(interntVedtak.målgrupper).hasSize(3)

            val målgruppe =
                InterntVedtakTestdata.PassAvBarn.vilkårperioder.målgrupper
                    .single { it.type == MålgruppeType.AAP }

            with(interntVedtak.målgrupper.single { it.type == MålgruppeType.AAP }) {
                assertThat(type).isEqualTo(MålgruppeType.AAP)
                assertThat(fom).isEqualTo(målgruppe.fom)
                assertThat(tom).isEqualTo(målgruppe.tom)
                assertThat(kilde).isEqualTo(KildeVilkårsperiode.MANUELL)
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)
                assertThat(begrunnelse).isEqualTo("målgruppe aap")
                with((faktaOgVurderinger as MålgruppeFaktaOgVurderingerDto).medlemskap!!) {
                    assertThat(svar).isEqualTo(SvarJaNei.JA_IMPLISITT)
                    assertThat(resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                }
            }
        }

        @Test
        fun `aktivitetsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            assertThat(interntVedtak.aktiviteter).hasSize(2)

            val aktivitet =
                InterntVedtakTestdata.PassAvBarn.vilkårperioder.aktiviteter
                    .single { it.resultat != ResultatVilkårperiode.SLETTET }

            with(interntVedtak.aktiviteter.single { it.resultat != ResultatVilkårperiode.SLETTET }) {
                assertThat(type).isEqualTo(AktivitetType.TILTAK)
                assertThat(fom).isEqualTo(aktivitet.fom)
                assertThat(tom).isEqualTo(aktivitet.tom)
                assertThat(kilde).isEqualTo(KildeVilkårsperiode.MANUELL)
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.IKKE_OPPFYLT)
                assertThat(begrunnelse).isEqualTo("aktivitet abd")
                with((faktaOgVurderinger as AktivitetPassAvBarnFaktaOgVurderingerDto).lønnet!!) {
                    assertThat(svar).isEqualTo(SvarJaNei.JA)
                    assertThat(resultat).isEqualTo(ResultatDelvilkårperiode.IKKE_OPPFYLT)
                }
            }
            val aktivitetSlettet =
                InterntVedtakTestdata.PassAvBarn.vilkårperioder.aktiviteter
                    .single { it.resultat == ResultatVilkårperiode.SLETTET }
            with(interntVedtak.aktiviteter.single { it.resultat == ResultatVilkårperiode.SLETTET }) {
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.SLETTET)
                assertThat(slettetKommentar).isEqualTo(aktivitetSlettet.slettetKommentar)
            }
        }

        @Test
        fun `beregningsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            val forventet =
                InterntVedtakTestdata.PassAvBarn.vedtak.data.beregningsresultat.perioder
                    .single()

            with(interntVedtak.beregningsresultat!!.tilsynBarn!!.single()) {
                assertThat(månedsbeløp).isEqualTo(forventet.månedsbeløp)
                assertThat(dagsats).isEqualTo(forventet.dagsats)
                assertThat(grunnlag.måned).isEqualTo(forventet.grunnlag.måned)
                assertThat(grunnlag.utgifterTotal).isEqualTo(forventet.grunnlag.utgifterTotal)
                assertThat(grunnlag.antallBarn).isEqualTo(forventet.grunnlag.antallBarn)
            }
        }

        @Test
        fun `vedtaksperiodefelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            val forventet =
                InterntVedtakTestdata.PassAvBarn.vedtak.data.vedtaksperioder
                    .single()

            assertThat(interntVedtak.vedtaksperioder).hasSize(1)
            with(interntVedtak.vedtaksperioder.single()) {
                assertThat(målgruppe).isEqualTo(FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE)
                assertThat(aktivitet).isEqualTo(AktivitetType.TILTAK)
                assertThat(fom).isEqualTo(forventet.fom)
                assertThat(tom).isEqualTo(forventet.tom)
            }
        }
    }

    @Nested
    inner class Læremidler {
        @BeforeEach
        fun setUp() {
            every { behandlingService.hentSaksbehandling(behandlingId) } returns InterntVedtakTestdata.Læremidler.behandling
            every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns InterntVedtakTestdata.Læremidler.vilkårperioder
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns InterntVedtakTestdata.Læremidler.grunnlagsdata
            every { barnService.finnBarnPåBehandling(behandlingId) } returns emptyList()
            every { vilkårService.hentVilkår(behandlingId) } returns emptyList()
            every { vedtakService.hentVedtak(behandlingId) } returns InterntVedtakTestdata.Læremidler.innvilgetVedtak
        }

        @Test
        fun `aktivitetsfelter spesifikke for læremidler skal mappes riktig`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            assertThat(interntVedtak.aktiviteter).hasSize(2)

            with(interntVedtak.aktiviteter.single { it.resultat == ResultatVilkårperiode.OPPFYLT }) {
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)
                with(faktaOgVurderinger as AktivitetLæremidlerFaktaOgVurderingerDto) {
                    assertThat(harUtgifter!!.svar).isEqualTo(SvarJaNei.JA)
                    assertThat(harUtgifter.resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                    assertThat(harRettTilUtstyrsstipend!!.svar).isEqualTo(SvarJaNei.NEI)
                    assertThat(harRettTilUtstyrsstipend.resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                    assertThat(prosent).isEqualTo(80)
                    assertThat(studienivå).isEqualTo(Studienivå.HØYERE_UTDANNING)
                }
            }
            with(interntVedtak.aktiviteter.single { it.resultat == ResultatVilkårperiode.IKKE_OPPFYLT }) {
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.IKKE_OPPFYLT)
                assertThat(type).isEqualTo(AktivitetType.UTDANNING)
                with(faktaOgVurderinger as AktivitetLæremidlerFaktaOgVurderingerDto) {
                    assertThat(harRettTilUtstyrsstipend!!.svar).isEqualTo(SvarJaNei.JA)
                    assertThat(harRettTilUtstyrsstipend.resultat).isEqualTo(ResultatDelvilkårperiode.IKKE_OPPFYLT)
                    assertThat(harUtgifter!!.svar).isEqualTo(SvarJaNei.JA)
                    assertThat(harUtgifter.resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                    assertThat(prosent).isEqualTo(80)
                    assertThat(studienivå).isEqualTo(Studienivå.VIDEREGÅENDE)
                }
            }
        }

        @Test
        fun `beregningsfelter skal bli riktig mappet`() {
            every { vedtakService.hentVedtak(behandlingId) } returns InterntVedtakTestdata.Læremidler.innvilgetVedtak

            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            val forventet =
                InterntVedtakTestdata.Læremidler.beregningsresultat
                    .tilDto(Beregningsplan(Beregningsomfang.ALLE_PERIODER))
                    .perioder
                    .single()

            with(interntVedtak.beregningsresultat!!.læremidler!!.single()) {
                assertThat(fom).isEqualTo(forventet.fom)
                assertThat(tom).isEqualTo(forventet.tom)
                assertThat(antallMåneder).isEqualTo(forventet.antallMåneder)
                assertThat(stønadsbeløpPerMåned).isEqualTo(forventet.stønadsbeløpPerMåned)
                assertThat(stønadsbeløpForPeriode).isEqualTo(forventet.stønadsbeløpForPeriode)
                assertThat(utbetalingsdato).isEqualTo(forventet.utbetalingsdato)
            }
        }

        @Test
        fun `Vedtak avslag skal mappes riktig`() {
            every { vedtakService.hentVedtak(behandlingId) } returns InterntVedtakTestdata.Læremidler.avslåttVedtak
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            val dummyAvslåttVedtak = InterntVedtakTestdata.Læremidler.avslåttVedtak.data

            assertThat(interntVedtak.vedtak!!).isEqualTo(
                VedtakAvslagInternt(
                    årsakerAvslag = dummyAvslåttVedtak.årsaker,
                    avslagBegrunnelse = dummyAvslåttVedtak.begrunnelse,
                ),
            )
        }

        @Test
        fun `Vedtak avslag skal mappes riktig for daglig reise`() {
            every { vedtakService.hentVedtak(behandlingId) } returns InterntVedtakTestdata.DagligReise.avslåttVedtak
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            val dummyAvslåttVedtak = InterntVedtakTestdata.DagligReise.avslåttVedtak.data

            assertThat(interntVedtak.vedtak!!).isEqualTo(
                VedtakAvslagInternt(
                    årsakerAvslag = dummyAvslåttVedtak.årsaker,
                    avslagBegrunnelse = dummyAvslåttVedtak.begrunnelse,
                ),
            )
        }

        @Test
        fun `vedtaksperiodefelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            val forventet = InterntVedtakTestdata.Læremidler.vedtaksperioder.single()

            assertThat(interntVedtak.vedtaksperioder).hasSize(1)
            with(interntVedtak.vedtaksperioder.single()) {
                assertThat(målgruppe).isEqualTo(forventet.målgruppe)
                assertThat(aktivitet).isEqualTo(forventet.aktivitet)
                assertThat(fom).isEqualTo(forventet.fom)
                assertThat(tom).isEqualTo(forventet.tom)
            }
        }
    }

    @Nested
    inner class Boutgifter {
        @BeforeEach
        fun setUp() {
            every { behandlingService.hentSaksbehandling(behandlingId) } returns InterntVedtakTestdata.Boutgifter.behandling
            every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns InterntVedtakTestdata.Boutgifter.vilkårperioder
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns InterntVedtakTestdata.Boutgifter.grunnlagsdata
            every { barnService.finnBarnPåBehandling(behandlingId) } returns emptyList()
            every { vilkårService.hentVilkår(behandlingId) } returns InterntVedtakTestdata.Boutgifter.vilkår
            every { vedtakService.hentVedtak(behandlingId) } returns InterntVedtakTestdata.Boutgifter.innvilgetVedtak
        }

        @Test
        fun `behandlingsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId)

            with(interntVedtak.behandling) {
                assertThat(behandlingId).isEqualTo(InterntVedtakTestdata.behandlingId)
                assertThat(eksternFagsakId).isEqualTo(1673L)
                assertThat(stønadstype).isEqualTo(Stønadstype.BOUTGIFTER)
                assertThat(årsak).isEqualTo(InterntVedtakTestdata.Boutgifter.behandling.årsak)
                assertThat(ident).isEqualTo(InterntVedtakTestdata.Boutgifter.behandling.ident)
                assertThat(opprettetTidspunkt).isEqualTo(InterntVedtakTestdata.Boutgifter.behandling.opprettetTid)
                assertThat(resultat).isEqualTo(InterntVedtakTestdata.Boutgifter.behandling.resultat)
                assertThat(vedtakstidspunkt).isEqualTo(vedtakstidspunkt)
                assertThat(saksbehandler).isEqualTo("saksbehandler")
                assertThat(beslutter).isEqualTo("saksbeh2")
            }
        }

        @Test
        fun `søknadsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId)

            assertThat(interntVedtak.søknad!!.mottattTidspunkt).isEqualTo(InterntVedtakTestdata.søknadMetadata.mottattTidspunkt)
        }

        @Test
        fun `målgruppefelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            assertThat(interntVedtak.målgrupper).hasSize(3)

            val målgruppe =
                InterntVedtakTestdata.Boutgifter.vilkårperioder.målgrupper
                    .single { it.type == MålgruppeType.AAP }

            with(interntVedtak.målgrupper.single { it.type == MålgruppeType.AAP }) {
                assertThat(type).isEqualTo(MålgruppeType.AAP)
                assertThat(fom).isEqualTo(målgruppe.fom)
                assertThat(tom).isEqualTo(målgruppe.tom)
                assertThat(kilde).isEqualTo(KildeVilkårsperiode.MANUELL)
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)
                assertThat(begrunnelse).isEqualTo("målgruppe aap")
                with((faktaOgVurderinger as MålgruppeFaktaOgVurderingerDto).medlemskap!!) {
                    assertThat(svar).isEqualTo(SvarJaNei.JA_IMPLISITT)
                    assertThat(resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                }
            }
        }

        @Test
        fun `aktivitetsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            assertThat(interntVedtak.aktiviteter).hasSize(2)

            val oppfyltAktivitet =
                InterntVedtakTestdata.Boutgifter.vilkårperioder.aktiviteter
                    .single { it.resultat == ResultatVilkårperiode.OPPFYLT }

            with(interntVedtak.aktiviteter.single { it.resultat == ResultatVilkårperiode.OPPFYLT }) {
                assertThat(type).isEqualTo(oppfyltAktivitet.type)
                assertThat(fom).isEqualTo(oppfyltAktivitet.fom)
                assertThat(tom).isEqualTo(oppfyltAktivitet.tom)
                assertThat(kilde).isEqualTo(KildeVilkårsperiode.MANUELL)
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)
                assertThat(begrunnelse).isNull()
            }

            val ikkeOppfyltAktivitet =
                InterntVedtakTestdata.Boutgifter.vilkårperioder.aktiviteter
                    .single { it.resultat == ResultatVilkårperiode.IKKE_OPPFYLT }
            with(interntVedtak.aktiviteter.single { it.resultat == ResultatVilkårperiode.IKKE_OPPFYLT }) {
                assertThat(type).isEqualTo(ikkeOppfyltAktivitet.type)
                assertThat(fom).isEqualTo(ikkeOppfyltAktivitet.fom)
                assertThat(tom).isEqualTo(ikkeOppfyltAktivitet.tom)
                assertThat(kilde).isEqualTo(KildeVilkårsperiode.MANUELL)
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.IKKE_OPPFYLT)
                assertThat(begrunnelse).isEqualTo("ikke oppfylt")
                with((faktaOgVurderinger as AktivitetBoutgifterFaktaOgVurderingerDto).lønnet) {
                    assertThat(resultat).isEqualTo(ResultatVilkårperiode.IKKE_OPPFYLT)
                }
            }
        }

        @Test
        fun `beregningsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            assertThat(interntVedtak.beregningsresultat!!.boutgifter!!).hasSize(2)

            val forventet =
                InterntVedtakTestdata.Boutgifter.innvilgetVedtak.data.beregningsresultat.perioder
                    .first()

            with(interntVedtak.beregningsresultat.boutgifter.first()) {
                assertThat(fom).isEqualTo(forventet.fom)
                assertThat(tom).isEqualTo(forventet.tom)
                assertThat(målgruppe).isEqualTo(forventet.grunnlag.målgruppe)
                assertThat(aktivitet).isEqualTo(forventet.grunnlag.aktivitet)
            }
        }

        @Test
        fun `vedtaksperiodefelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            val forventedeVedtaksperioder = InterntVedtakTestdata.Boutgifter.innvilgetVedtak.data.vedtaksperioder

            assertThat(interntVedtak.vedtaksperioder).hasSize(forventedeVedtaksperioder.size)
            interntVedtak.vedtaksperioder.zip(forventedeVedtaksperioder).forEach { (faktisk, forventet) ->
                assertThat(faktisk.målgruppe).isEqualTo(forventet.målgruppe)
                assertThat(faktisk.aktivitet).isEqualTo(forventet.aktivitet)
                assertThat(faktisk.fom).isEqualTo(forventet.fom)
                assertThat(faktisk.tom).isEqualTo(forventet.tom)
            }
        }

        @Test
        fun `Vedtak avslag skal mappes riktig`() {
            val dummyAvslåttVedtak = InterntVedtakTestdata.Boutgifter.avslåttVedtak
            every { vedtakService.hentVedtak(behandlingId) } returns dummyAvslåttVedtak
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            assertThat(interntVedtak.vedtak!!).isEqualTo(
                VedtakAvslagInternt(
                    årsakerAvslag = dummyAvslåttVedtak.data.årsaker,
                    avslagBegrunnelse = dummyAvslåttVedtak.data.begrunnelse,
                ),
            )
        }

        @Test
        fun `fakta om løpende utgifter for en bolig skal mappes`() {
            val fakta = FaktaLøpendeUtgifterEnBolig(utgiftHjemsted = 1000, utgiftAktivitetssted = 1500)
            val vilkår =
                InterntVedtakTestdata.Boutgifter.vilkår.first().copy(
                    type = VilkårType.LØPENDE_UTGIFTER_EN_BOLIG,
                    fom = 1 januar 2026,
                    tom = 31 januar 2026,
                    utgift = 500,
                    fakta = fakta,
                )
            every { vilkårService.hentVilkår(behandlingId) } returns listOf(vilkår)

            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            val mappetFakta = interntVedtak.vilkår.single().fakta as VilkårFaktaLøpendeUtgifterEnBoligInterntVedtak

            assertThat(mappetFakta.utgiftHjemsted).isEqualTo(1000)
            assertThat(mappetFakta.utgiftAktivitetssted).isEqualTo(1500)
        }

        @Test
        fun `Opphør skal mappes riktig`() {
            val dummyOpphørtVedtak = InterntVedtakTestdata.Boutgifter.opphørtVedtak
            every { vedtakService.hentVedtak(behandlingId) } returns dummyOpphørtVedtak
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            assertThat(interntVedtak.vedtak!!).isEqualTo(
                VedtakOpphørInternt(
                    årsakerOpphør = dummyOpphørtVedtak.data.årsaker,
                    opphørBegrunnelse = dummyOpphørtVedtak.data.begrunnelse,
                ),
            )
        }
    }

    @Nested
    inner class DagligReise {
        @BeforeEach
        fun setUp() {
            every { behandlingService.hentSaksbehandling(behandlingId) } returns InterntVedtakTestdata.DagligReise.behandling
            every { barnService.finnBarnPåBehandling(behandlingId) } returns InterntVedtakTestdata.PassAvBarn.behandlingBarn
            every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns InterntVedtakTestdata.DagligReise.vilkårperioderTso
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns InterntVedtakTestdata.DagligReise.grunnlagsdata
            every { vilkårService.hentVilkår(behandlingId) } returns
                InterntVedtakTestdata.DagligReise.vilkårOffentligTransport +
                InterntVedtakTestdata.DagligReise.vilkårPrivatBil
            every { vedtakService.hentVedtak(behandlingId) } returns InterntVedtakTestdata.DagligReise.innvilgetVedtakTso()
        }

        @Test
        fun `behandlingsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            with(interntVedtak.behandling) {
                assertThat(behandlingId).isEqualTo(InterntVedtakTestdata.behandlingId)
                assertThat(eksternFagsakId).isEqualTo(1673L)
                assertThat(stønadstype).isEqualTo(Stønadstype.DAGLIG_REISE_TSO)
                assertThat(årsak).isEqualTo(InterntVedtakTestdata.DagligReise.behandling.årsak)
                assertThat(ident).isEqualTo(InterntVedtakTestdata.DagligReise.behandling.ident)
                assertThat(opprettetTidspunkt).isEqualTo(InterntVedtakTestdata.DagligReise.behandling.opprettetTid)
                assertThat(resultat).isEqualTo(InterntVedtakTestdata.DagligReise.behandling.resultat)
                assertThat(vedtakstidspunkt).isEqualTo(vedtakstidspunkt)
                assertThat(saksbehandler).isEqualTo("saksbehandler")
                assertThat(beslutter).isEqualTo("saksbeh2")
            }
        }

        @Test
        fun `søknadsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)

            assertThat(interntVedtak.søknad!!.mottattTidspunkt).isEqualTo(InterntVedtakTestdata.søknadMetadata.mottattTidspunkt)
        }

        @Test
        fun `målgruppefelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            assertThat(interntVedtak.målgrupper).hasSize(3)

            val målgruppe =
                InterntVedtakTestdata.DagligReise.vilkårperioderTso.målgrupper
                    .single { it.type == MålgruppeType.AAP }

            with(interntVedtak.målgrupper.single { it.type == MålgruppeType.AAP }) {
                assertThat(type).isEqualTo(MålgruppeType.AAP)
                assertThat(fom).isEqualTo(målgruppe.fom)
                assertThat(tom).isEqualTo(målgruppe.tom)
                assertThat(kilde).isEqualTo(KildeVilkårsperiode.MANUELL)
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)
                assertThat(begrunnelse).isEqualTo("målgruppe aap")
                with((faktaOgVurderinger as MålgruppeFaktaOgVurderingerDto).medlemskap!!) {
                    assertThat(svar).isEqualTo(SvarJaNei.JA_IMPLISITT)
                    assertThat(resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                }
            }
        }

        @Test
        fun `aktivitetsfelter skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            assertThat(interntVedtak.aktiviteter).hasSize(2)

            val aktivitet =
                InterntVedtakTestdata.DagligReise.vilkårperioderTso.aktiviteter
                    .first()

            with(interntVedtak.aktiviteter.first()) {
                assertThat(type).isEqualTo(AktivitetType.TILTAK)
                assertThat(fom).isEqualTo(aktivitet.fom)
                assertThat(tom).isEqualTo(aktivitet.tom)
                assertThat(kilde).isEqualTo(KildeVilkårsperiode.MANUELL)
                assertThat(resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)
                with((faktaOgVurderinger as AktivitetDagligReiseTsoFaktaOgVurderingerDto).lønnet!!) {
                    assertThat(svar).isEqualTo(SvarJaNei.NEI)
                    assertThat(resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                }
            }
        }

        @Test
        fun `rammevedtak for privatBil skal bli riktig mappet`() {
            val interntVedtak = service.lagInterntVedtak(behandlingId = behandlingId)
            val forventet = InterntVedtakTestdata.DagligReise.rammevedtakPrivatBil.reiser

            interntVedtak.rammevedtakPrivatBil?.reiser?.forEachIndexed { index, reise ->
                val faktiskGrunnlag = reise.grunnlag
                val forventetGrunnlag = forventet[index].grunnlag

                assertThat(faktiskGrunnlag.fom).isEqualTo(forventetGrunnlag.fom)
                assertThat(faktiskGrunnlag.tom).isEqualTo(forventetGrunnlag.tom)
                assertThat(faktiskGrunnlag.vedtaksperioder).isEqualTo(forventetGrunnlag.vedtaksperioder)
                assertThat(faktiskGrunnlag.totalReiseavstand).isEqualTo(forventetGrunnlag.totalReiseavstand)

                assertThat(faktiskGrunnlag.delperioder).hasSameSizeAs(forventetGrunnlag.delperioder)
                faktiskGrunnlag.delperioder.forEachIndexed { delIndex, faktiskDelperiode ->
                    val forventetDelperiode = forventetGrunnlag.delperioder[delIndex]
                    assertThat(faktiskDelperiode.fom).isEqualTo(forventetDelperiode.fom)
                    assertThat(faktiskDelperiode.tom).isEqualTo(forventetDelperiode.tom)
                    assertThat(faktiskDelperiode.reisedagerPerUke).isEqualTo(forventetDelperiode.reisedagerPerUke)
                    assertThat(faktiskDelperiode.ekstrakostnader).isEqualTo(forventetDelperiode.ekstrakostnader)
                    assertThat(faktiskDelperiode.satser).isEqualTo(forventetDelperiode.satser)
                }
            }
        }
    }

    @Nested
    inner class ReiseOppstartAvslutningHjemreise {
        private val data = InterntVedtakTestdata.ReiseOppstartAvslutningHjemreise

        @ParameterizedTest
        @EnumSource(
            value = Stønadstype::class,
            names = ["REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO", "REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR"],
        )
        fun `vilkår og beregningsresultat skal mappes med foreldreskap og sortering`(stønadstype: Stønadstype) {
            mock(stønadstype)

            val interntVedtak = service.lagInterntVedtak(behandlingId)

            assertThat(interntVedtak.behandling.stønadstype).isEqualTo(stønadstype)
            val vilkårperioder = data.vilkårperioder(stønadstype)
            assertThat(vilkårperioder.målgrupper).isNotEmpty()
            assertThat(vilkårperioder.aktiviteter).isNotEmpty()
            assertThat(vilkårperioder.aktiviteter.single().globalId).isEqualTo(data.aktivitetId)
            assertThat(interntVedtak.målgrupper).hasSize(1)
            assertThat(interntVedtak.aktiviteter).hasSize(1)

            val målgruppe = interntVedtak.målgrupper.single()
            assertThat(målgruppe.fom).isEqualTo(1 januar 2025)
            assertThat(målgruppe.tom).isEqualTo(28 februar 2025)
            assertThat(målgruppe.resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)

            val aktivitet = interntVedtak.aktiviteter.single()
            assertThat(aktivitet.type).isEqualTo(AktivitetType.TILTAK)
            assertThat(aktivitet.fom).isEqualTo(1 januar 2025)
            assertThat(aktivitet.tom).isEqualTo(28 februar 2025)
            assertThat(aktivitet.resultat).isEqualTo(ResultatVilkårperiode.OPPFYLT)

            when (stønadstype) {
                Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO -> {
                    assertThat(målgruppe.type).isEqualTo(MålgruppeType.NEDSATT_ARBEIDSEVNE)
                    val fakta = målgruppe.faktaOgVurderinger as MålgruppeFaktaOgVurderingerDto
                    assertThat(fakta.medlemskap!!.svar).isEqualTo(SvarJaNei.JA)
                    assertThat(fakta.medlemskap.resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                    assertThat(fakta.utgifterDekketAvAnnetRegelverk!!.svar).isEqualTo(SvarJaNei.NEI)
                    assertThat(fakta.aldersvilkår!!.svar).isEqualTo(SvarJaNei.JA)
                    assertThat(fakta.aldersvilkår.resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                    assertThat(fakta.mottarSykepengerForFulltidsstilling!!.svar).isEqualTo(SvarJaNei.NEI)

                    val aktivitetsfakta =
                        aktivitet.faktaOgVurderinger as AktivitetReiseOppstartAvslutningHjemreiseTsoFaktaOgVurderingerDto
                    assertThat(aktivitetsfakta.lønnet!!.svar).isEqualTo(SvarJaNei.NEI)
                    assertThat(aktivitetsfakta.lønnet.resultat).isEqualTo(ResultatDelvilkårperiode.OPPFYLT)
                }

                Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR -> {
                    assertThat(målgruppe.type).isEqualTo(MålgruppeType.DAGPENGER)
                    assertThat(målgruppe.faktaOgVurderinger).isEqualTo(MålgruppeFaktaOgVurderingerDto())
                    assertThat(aktivitet.faktaOgVurderinger)
                        .isEqualTo(AktivitetReiseOppstartAvslutningHjemreiseTsrFaktaOgVurderingerDto)
                }

                else -> error("Ukjent ROAH-stønadstype=$stønadstype")
            }

            assertThat(interntVedtak.vilkår).isEmpty()
            val paraplyer = interntVedtak.roahVilkår!!
            assertThat(paraplyer.map { it.midlertidigBosted.fom }).containsExactly(1 januar 2025, 1 februar 2025)
            assertThat(paraplyer.map { it.reiser.map { reise -> reise.fom } })
                .containsExactly(
                    listOf(5 januar 2025, 15 januar 2025),
                    listOf(3 februar 2025, 12 februar 2025),
                )

            val januar = paraplyer[0]
            assertThat(januar.midlertidigBosted.fakta)
                .isEqualTo(
                    VilkårFaktaROAHMidlertidigBostedInterntVedtak(
                        aktivitetId = no.nav.tilleggsstonader.sak.util.dummyAktivitetId,
                        fraAdresse = "Adresse fra januar",
                        tilAdresse = "Adresse til januar",
                        antallHjemreiserOrdinærKvote = 4,
                        begrunnelseAntallHjemreiser = "Fire hjemreiser i ordinær kvote",
                    ),
                )
            assertThat(
                januar.midlertidigBosted.delvilkår
                    .single()
                    .vurderinger,
            ).containsExactly(
                VurderingInterntVedtak("Må bruker midlertidig bo borte hjemmefra for å delta på aktiviteten?", "Ja", "Må bo borte"),
                VurderingInterntVedtak("Har bruker barn under 18 år som flytter med?", "Nei", null),
                VurderingInterntVedtak("Har bruker barn som ikke har fullført 4. skoleår, som bor hjemme?", "Nei", null),
                VurderingInterntVedtak(
                    "Har bruker dokumentert andre varige særskilte behov som gir rett på flere hjemreiser?",
                    "Ja",
                    "Fire hjemreiser i ordinær kvote",
                ),
            )

            val offentligTransport = januar.reiser[0]
            assertThat(offentligTransport.fakta)
                .isEqualTo(
                    VilkårFaktaROAHOffentligTransportInterntVedtak(
                        reiseId = ReiseId.fromString("501464ca-20dc-4f6c-b3e8-c83bd98b3e31"),
                        aktivitetId = no.nav.tilleggsstonader.sak.util.dummyAktivitetId,
                        typeReiseformål = TypeReiseformål.OPPSTART,
                        nødvendigUtgift = NødvendigUtgift(SvarJaNei.JA, "Dokumentert nødvendig"),
                        utgifterOffentligTransport = BigDecimal("210"),
                        begrunnelse = "Enkeltbillett til oppstart",
                    ),
                )
            assertThat(offentligTransport.delvilkår.single().vurderinger)
                .containsExactly(
                    VurderingInterntVedtak("Har bruker utgifter til reisen?", "Ja", null),
                    VurderingInterntVedtak("Har bruker mulighet til å reise med offentlig transport?", "Ja", null),
                    VurderingInterntVedtak("Har bruker dokumenterte utgifter til reisen?", "Ja", "Enkeltbillett til oppstart"),
                )

            val privatBil = januar.reiser[1]
            assertThat(privatBil.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
            assertThat(privatBil.fakta)
                .isEqualTo(
                    VilkårFaktaROAHPrivatBilInterntVedtak(
                        reiseId = ReiseId.fromString("601464ca-20dc-4f6c-b3e8-c83bd98b3e31"),
                        aktivitetId = no.nav.tilleggsstonader.sak.util.dummyAktivitetId,
                        typeReiseformål = TypeReiseformål.AVSLUTNING,
                        nødvendigUtgift = NødvendigUtgift(SvarJaNei.NEI, "Offentlig transport passer ikke"),
                        reiseavstand = BigDecimal("83.4"),
                        bompenger = BigDecimal("21.5"),
                        fergekostnad = BigDecimal("44"),
                        parkering = BigDecimal("12"),
                        piggdekkavgift = BigDecimal("7"),
                        begrunnelse = "Parkering dokumentert særskilt",
                    ),
                )

            val februar = paraplyer[1]
            assertThat(februar.midlertidigBosted.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
            assertThat(februar.reiser.map { it.resultat }).containsOnly(Vilkårsresultat.IKKE_OPPFYLT)
            assertThat(februar.midlertidigBosted.fakta)
                .isEqualTo(
                    VilkårFaktaROAHMidlertidigBostedInterntVedtak(
                        aktivitetId = no.nav.tilleggsstonader.sak.util.dummyAktivitetId,
                        fraAdresse = "Adresse fra februar",
                        tilAdresse = "Adresse til februar",
                        antallHjemreiserOrdinærKvote = 7,
                        begrunnelseAntallHjemreiser = "Sju hjemreiser på grunn av dokumentert behov",
                    ),
                )
            val ubestemt = februar.reiser[1]
            assertThat(ubestemt.fakta)
                .isEqualTo(
                    VilkårFaktaROAHUbestemtInterntVedtak(
                        reiseId = ReiseId.fromString("701464ca-20dc-4f6c-b3e8-c83bd98b3e31"),
                        aktivitetId = no.nav.tilleggsstonader.sak.util.dummyAktivitetId,
                        typeReiseformål = TypeReiseformål.HJEMREISE,
                    ),
                )

            val beregningsresultat = interntVedtak.beregningsresultat!!.reiseOppstartAvslutningHjemreise!!
            assertThat(beregningsresultat.perioder.map { it.fom }).containsExactly(1 januar 2025, 1 februar 2025)
            assertThat(beregningsresultat.perioder.map { it.adresseOriginaltBosted })
                .containsExactly("Adresse fra januar", "Adresse fra februar")
            assertThat(beregningsresultat.perioder.map { it.adresseMidlertidigBosted })
                .containsExactly("Adresse til januar", "Adresse til februar")
            assertThat(beregningsresultat.perioder.map { it.tiltaksvariant })
                .containsExactly(TypeAktivitet.GRUPPEAMO, TypeAktivitet.GRUPPEAMO)
            assertThat(beregningsresultat.perioder.flatMap { it.reiser.map { reise -> reise.reiseId } })
                .containsExactly(
                    ReiseId.fromString("601464ca-20dc-4f6c-b3e8-c83bd98b3e31"),
                    ReiseId.fromString("801464ca-20dc-4f6c-b3e8-c83bd98b3e31"),
                )
            val privatBilGrunnlag =
                beregningsresultat.perioder[0]
                    .reiser
                    .single()
                    .grunnlag as BeregningsgrunnlagPrivatBilDto
            assertThat(privatBilGrunnlag.fom).isEqualTo(15 januar 2025)
            assertThat(privatBilGrunnlag.tom).isEqualTo(15 januar 2025)
            assertThat(privatBilGrunnlag.typeReiseformål).isEqualTo(TypeReiseformål.AVSLUTNING)
            assertThat(privatBilGrunnlag.sats).isEqualTo(BigDecimal("3.5"))
            assertThat(privatBilGrunnlag.totalReiseavstand).isEqualTo(BigDecimal("83.4"))
            assertThat(privatBilGrunnlag.ekstrakostnader.bompenger).isEqualTo(BigDecimal("21.5"))
            assertThat(privatBilGrunnlag.ekstrakostnader.fergekostnad).isEqualTo(BigDecimal("44"))
            assertThat(privatBilGrunnlag.ekstrakostnader.parkering).isEqualTo(BigDecimal("12"))
            assertThat(privatBilGrunnlag.ekstrakostnader.piggdekkavgift).isEqualTo(BigDecimal("7"))
            assertThat(privatBilGrunnlag.begrunnelse).isEqualTo("Kjøring til avslutning")
            assertThat(privatBilGrunnlag.vedtaksperioder.single().fom).isEqualTo(15 januar 2025)
            assertThat(privatBilGrunnlag.vedtaksperioder.single().tom).isEqualTo(15 januar 2025)
            val offentligTransportGrunnlag =
                beregningsresultat.perioder[1]
                    .reiser
                    .single()
                    .grunnlag as BeregningsgrunnlagOffentligTransportDto
            assertThat(offentligTransportGrunnlag.fom).isEqualTo(3 februar 2025)
            assertThat(offentligTransportGrunnlag.tom).isEqualTo(3 februar 2025)
            assertThat(offentligTransportGrunnlag.typeReiseformål).isEqualTo(TypeReiseformål.OPPSTART)
            assertThat(offentligTransportGrunnlag.utgifter).isEqualTo(BigDecimal("425.5"))
            assertThat(offentligTransportGrunnlag.begrunnelse).isEqualTo("Billett til oppstart")
            assertThat(offentligTransportGrunnlag.vedtaksperioder.single().fom).isEqualTo(3 februar 2025)
            assertThat(offentligTransportGrunnlag.vedtaksperioder.single().tom).isEqualTo(3 februar 2025)
            assertThat(
                beregningsresultat.perioder[1]
                    .reiser
                    .single()
                    .beløp,
            ).isEqualTo(BigDecimal("425.5"))
            assertThat(interntVedtak.vedtaksperioder).hasSize(2)

            val reiserMedArvetResultat =
                data.vilkår
                    .tilParaplyvilkår()
                    .single { it.fom == 1 februar 2025 }
                    .reiser
            assertThat(reiserMedArvetResultat.map { it.resultat }).containsOnly(Vilkårsresultat.IKKE_OPPFYLT)
            assertThat(reiserMedArvetResultat.map { it.resultatSomSkalLagres() }).containsOnly(Vilkårsresultat.OPPFYLT)

            val slettetOrphan = interntVedtak.roahSlettedeReiser!!.single()
            assertThat(slettetOrphan.type).isEqualTo(VilkårType.ROAH_HJEMREISE)
            assertThat(slettetOrphan.resultat).isEqualTo(Vilkårsresultat.SLETTET)
            assertThat(slettetOrphan.slettetKommentar).isEqualTo("Slettet reise uten aktivt paraplyvilkår")
            assertThat(slettetOrphan.fakta)
                .isEqualTo(
                    VilkårFaktaROAHUbestemtInterntVedtak(
                        reiseId = ReiseId.fromString("901464ca-20dc-4f6c-b3e8-c83bd98b3e31"),
                        aktivitetId = no.nav.tilleggsstonader.sak.util.dummyAktivitetId,
                        typeReiseformål = TypeReiseformål.HJEMREISE,
                    ),
                )
            assertThat(
                paraplyer
                    .flatMap { it.reiser }
                    .mapNotNull { it.fakta as? VilkårFaktaROAHUbestemtInterntVedtak }
                    .map { it.reiseId },
            ).doesNotContain(ReiseId.fromString("901464ca-20dc-4f6c-b3e8-c83bd98b3e31"))
        }

        @Test
        fun `aktiv reise uten paraplyvilkår gir feil`() {
            mock(Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO)
            val orphan =
                data.vilkår[1].copy(
                    parentVilkår = VilkårGlobalId.random(),
                    status = VilkårStatus.NY,
                    resultat = Vilkårsresultat.OPPFYLT,
                    slettetKommentar = null,
                )
            every { vilkårService.hentVilkår(behandlingId) } returns data.vilkår + orphan

            assertThatThrownBy { service.lagInterntVedtak(behandlingId) }
                .isInstanceOf(Feil::class.java)
                .hasMessageContaining("Fant reiser som ikke hører til et paraplyvilkår i behandlingen")
        }

        private fun mock(stønadstype: Stønadstype) {
            every { behandlingService.hentSaksbehandling(behandlingId) } returns data.behandling(stønadstype)
            every { vilkårperiodeService.hentVilkårperioder(behandlingId) } returns data.vilkårperioder(stønadstype)
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns data.grunnlagsdata
            every { barnService.finnBarnPåBehandling(behandlingId) } returns emptyList()
            every { vilkårService.hentVilkår(behandlingId) } returns data.vilkår
            every { vedtakService.hentVedtak(behandlingId) } returns data.innvilgetVedtak(stønadstype)
        }
    }
}
