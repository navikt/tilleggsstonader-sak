package no.nav.tilleggsstonader.sak.opplysninger.grunnlag

import io.mockk.every
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Datoperiode
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.ytelse.EnsligForsørgerStønadstype
import no.nav.tilleggsstonader.kontrakter.ytelse.TypeYtelsePeriode
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePeriode
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePerioderRequest
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandling.barn.BarnService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.infrastruktur.mocks.PdlClientMockConfig
import no.nav.tilleggsstonader.sak.infrastruktur.mocks.PdlClientMockConfig.Companion.familierelasjonerBarn
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagBarnAndreForeldreSaksinformasjon
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.GeneriskFaktaGrunnlagTestUtil.faktaGrunnlagBarnAnnenForelder
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.PeriodeBarnetilsynEF
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PdlClient
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelsePerioderUtil
import no.nav.tilleggsstonader.sak.util.PdlTestdataHelper.pdlBarn
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.behandlingBarn
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.fagsakpersoner
import no.nav.tilleggsstonader.sak.vedtak.VedtakRepository
import no.nav.tilleggsstonader.sak.vedtak.domain.VedtaksperiodeBeregningTestUtil.vedtaksperiodeBeregning
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.beregningsgrunnlag
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.beregningsresultatForMåned
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.innvilgetVedtak
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.PassAvBarnTestUtil.vedtaksperiodeGrunnlag
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.domain.BeregningsresultatPassAvBarn
import no.nav.tilleggsstonader.sak.vedtak.passAvBarn.domain.UtgiftBarn
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.web.client.ResourceAccessException
import java.time.LocalDate

class FaktaGrunnlagServiceIntegrationTest : CleanDatabaseIntegrationTest() {
    @Autowired
    lateinit var faktaGrunnlagService: FaktaGrunnlagService

    @Autowired
    lateinit var faktaGrunnlagRepository: FaktaGrunnlagRepository

    @Autowired
    lateinit var vedtakRepository: VedtakRepository

    @Autowired
    lateinit var barnService: BarnService

    @Autowired
    lateinit var pdlClient: PdlClient

    val fagsak = fagsak(identer = fagsakpersoner(PdlClientMockConfig.SØKER_FNR))
    val behandling = behandling(fagsak)

    @BeforeEach
    fun setUp() {
        testoppsettService.lagreFagsak(fagsak)
        testoppsettService.lagre(behandling, opprettGrunnlagsdata = false)
        every { pdlClient.hentBarn(any()) } returns
            mapOf(
                PdlClientMockConfig.BARN_FNR to pdlBarn(forelderBarnRelasjon = familierelasjonerBarn()),
            )
    }

    @Test
    fun `skal ikke opprette grunnlag hvis det allerede finnes`() {
        faktaGrunnlagRepository.insert(faktaGrunnlagBarnAnnenForelder(behandlingId = behandling.id))

        val resultat = faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandlingId = behandling.id)

        assertThat(resultat).isEqualTo(FaktaGrunnlagOpprettResultat.IkkeOpprettet)
        verify(exactly = 0) { ytelseClient.hentYtelser(any()) }
    }

    @Test
    fun `skal ikke hente EF for andre stønadstyper`() {
        val fagsakLæremidler = fagsak(stønadstype = Stønadstype.LÆREMIDLER, identer = fagsakpersoner(PdlClientMockConfig.SØKER_FNR))
        val behandlingLæremidler = behandling(fagsakLæremidler)
        testoppsettService.lagreFagsak(fagsakLæremidler)
        testoppsettService.lagre(behandlingLæremidler, opprettGrunnlagsdata = false)

        faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandlingId = behandlingLæremidler.id)

        verify(exactly = 0) { ytelseClient.hentYtelser(any()) }
    }

    @Nested
    inner class FaktaGrunnlagPersonopplysningerTest {
        @Test
        fun `skal opprette grunnlag til behandlingBarn`() {
            barnRepository.insert(behandlingBarn(behandlingId = behandling.id, personIdent = PdlClientMockConfig.BARN_FNR))

            faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandling.id)

            val grunnlagsdata =
                faktaGrunnlagService
                    .hentPersonopplysningerGrunnlag(behandling.id)
                    .data

            assertThat(grunnlagsdata.barn).hasSize(1)
        }

        @Test
        fun `skal kaste feil hvis man ikke finner barn i PDL - då er det noe som er feil med barn på behandlingen`() {
            barnRepository.insert(behandlingBarn(behandlingId = behandling.id))

            assertThatThrownBy {
                faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandling.id)
            }.hasMessageContaining("Finner ikke grunnlag for barn")
        }
    }

    @Nested
    inner class FaktaGrunnlagBarnAndreForeldreSaksinformasjonTest {
        val fagsakAnnenForelder = fagsak(identer = fagsakpersoner(PdlClientMockConfig.ANNEN_FORELDER_FNR))
        val behandlingAnnenForelder =
            behandling(
                fagsakAnnenForelder,
                resultat = BehandlingResultat.INNVILGET,
                status = BehandlingStatus.FERDIGSTILT,
            )

        val vedtakperiode = Datoperiode(fom = LocalDate.of(2025, 1, 1), tom = LocalDate.of(2025, 1, 10))

        @BeforeEach
        fun setUp() {
            val barn = behandlingBarn(behandlingId = behandling.id, personIdent = PdlClientMockConfig.BARN_FNR)
            barnService.opprettBarn(listOf(barn))
        }

        @Test
        fun `skal hente opp riktig type av faktagrunnlag`() {
            faktaGrunnlagRepository.insert(faktaGrunnlagBarnAnnenForelder(behandlingId = behandling.id))

            val grunnlag = hentGrunnlag()

            assertThat(grunnlag.data).isInstanceOf(FaktaGrunnlagBarnAndreForeldreSaksinformasjon::class.java)
        }

        @Test
        fun `skal opprette grunnlag for annen forelder`() {
            opprettVedtakAnnenForelder()

            faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandlingId = behandling.id)

            val grunnlagAndreForeldre = hentGrunnlag()
            with(grunnlagAndreForeldre.data) {
                assertThat(this.identBarn).isEqualTo(PdlClientMockConfig.BARN_FNR)
                assertThat(this.andreForeldre).hasSize(1)
                assertThat(this.andreForeldre[0].ident).isEqualTo(PdlClientMockConfig.ANNEN_FORELDER_FNR)
                assertThat(this.andreForeldre[0].vedtaksperioderBarn).containsExactly(vedtakperiode)
            }
        }

        @Test
        fun `skal opprette grunnlag selv om annen forelder ikke har vedtak`() {
            every { pdlClient.hentBarn(any()) } returns
                mapOf(
                    PdlClientMockConfig.BARN_FNR to pdlBarn(),
                )

            faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandlingId = behandling.id)

            val grunnlagAndreForeldre = hentGrunnlag()

            assertThat(grunnlagAndreForeldre.data.identBarn).isEqualTo(PdlClientMockConfig.BARN_FNR)
            assertThat(grunnlagAndreForeldre.data.andreForeldre).isEmpty()
            verify(exactly = 0) { ytelseClient.hentYtelser(any()) }
        }

        @Test
        fun `skal lagre EF-barnetilsyn uten TS-fagsak og hente en gang for samme forelder til flere barn`() {
            val efPeriode = PeriodeBarnetilsynEF(fom = 1 januar 2026, tom = null)
            barnService.opprettBarn(listOf(behandlingBarn(behandlingId = behandling.id, personIdent = PdlClientMockConfig.BARN2_FNR)))
            every { pdlClient.hentBarn(any()) } returns
                mapOf(
                    PdlClientMockConfig.BARN_FNR to pdlBarn(forelderBarnRelasjon = familierelasjonerBarn()),
                    PdlClientMockConfig.BARN2_FNR to pdlBarn(forelderBarnRelasjon = familierelasjonerBarn()),
                )
            every { ytelseClient.hentYtelser(any()) } returns
                YtelsePerioderUtil.ytelsePerioderDto(
                    perioder =
                        listOf(
                            YtelsePeriode.EnsligForsørger(
                                fom = efPeriode.fom,
                                tom = efPeriode.tom,
                                ensligForsørgerStønadstype = EnsligForsørgerStønadstype.BARNETILSYN,
                                erNyttRegelverk2026 = false,
                            ),
                        ),
                    kildeResultat = listOf(YtelsePerioderUtil.kildeResultatEnsligForsørger()),
                )

            faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandlingId = behandling.id)

            val grunnlag = faktaGrunnlagService.hentGrunnlagsdata(behandlingId = behandling.id).saksinformasjonAndreForeldre
            assertThat(grunnlag).hasSize(2)
            grunnlag.forEach {
                val annenForelder = it.data.andreForeldre.single()
                assertThat(annenForelder.vedtaksperioderBarn).isEmpty()
                assertThat(annenForelder.barnetilsynEF?.perioder).containsExactly(efPeriode)
                assertThat(annenForelder.barnetilsynEF?.hentetFom).isEqualTo(LocalDate.now().minusYears(3))
                assertThat(annenForelder.barnetilsynEF?.hentetTom).isEqualTo(LocalDate.now().plusYears(1))
            }
            verify(exactly = 1) {
                ytelseClient.hentYtelser(
                    YtelsePerioderRequest(
                        ident = PdlClientMockConfig.ANNEN_FORELDER_FNR,
                        fom = LocalDate.now().minusYears(3),
                        tom = LocalDate.now().plusYears(1),
                        typer = listOf(TypeYtelsePeriode.ENSLIG_FORSØRGER),
                    ),
                )
            }
        }

        @Test
        fun `skal propagere EF-oppslagsfeil ved opprettelse av faktagrunnlaget`() {
            val feil = ResourceAccessException("upstream-data")
            every { ytelseClient.hentYtelser(any()) } throws feil

            val propagertFeil =
                assertThrows<ResourceAccessException> {
                    faktaGrunnlagService.opprettGrunnlagHvisDetIkkeEksisterer(behandlingId = behandling.id)
                }

            assertThat(propagertFeil).isSameAs(feil)
        }

        private fun hentGrunnlag() = faktaGrunnlagService.hentFaktaGrunnlagBarnAndreForeldre(behandling.id)

        private fun opprettVedtakAnnenForelder() {
            testoppsettService.lagreFagsak(fagsakAnnenForelder)
            testoppsettService.lagre(behandlingAnnenForelder, opprettGrunnlagsdata = false)
            val barn = behandlingBarn(behandlingId = behandlingAnnenForelder.id, personIdent = PdlClientMockConfig.BARN_FNR)
            barnService.opprettBarn(listOf(barn))

            val vedtaksperiodeBeregning = vedtaksperiodeBeregning(fom = vedtakperiode.fom, tom = vedtakperiode.tom)
            val beregningsgrunnlag =
                beregningsgrunnlag(
                    vedtaksperioder = listOf(vedtaksperiodeGrunnlag(vedtaksperiodeBeregning)),
                    utgifter = listOf(UtgiftBarn(barnId = barn.id, 100)),
                )
            val beregningsresultat = beregningsresultatForMåned(grunnlag = beregningsgrunnlag)
            val vedtak =
                innvilgetVedtak(
                    behandlingId = behandlingAnnenForelder.id,
                    beregningsresultat = BeregningsresultatPassAvBarn(listOf(beregningsresultat)),
                )
            vedtakRepository.insert(vedtak)
        }
    }
}
