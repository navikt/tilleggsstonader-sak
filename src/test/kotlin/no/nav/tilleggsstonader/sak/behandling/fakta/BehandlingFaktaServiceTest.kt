package no.nav.tilleggsstonader.sak.behandling.fakta

import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.kontrakter.felles.Hovedytelse
import no.nav.tilleggsstonader.kontrakter.felles.JsonMapperProvider.jsonMapper
import no.nav.tilleggsstonader.kontrakter.felles.Språkkode
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.søknad.JaNei
import no.nav.tilleggsstonader.kontrakter.søknad.Vedleggstype
import no.nav.tilleggsstonader.kontrakter.søknad.felles.AnnenAktivitetType
import no.nav.tilleggsstonader.kontrakter.søknad.felles.DrivstoffType
import no.nav.tilleggsstonader.kontrakter.søknad.felles.Transportmiddel
import no.nav.tilleggsstonader.kontrakter.søknad.flytting.Flyttemåte
import no.nav.tilleggsstonader.kontrakter.søknad.flytting.Flytteårsak
import no.nav.tilleggsstonader.kontrakter.søknad.flytting.UtgifterDekketPåAnnenMåte
import no.nav.tilleggsstonader.kontrakter.søknad.reisetilsamling.AktivitetTypeUtdanning
import no.nav.tilleggsstonader.kontrakter.søknad.roah.ROAHTypeReise
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.behandling.barn.BarnService
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.felles.domain.BarnId
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Sporbar
import no.nav.tilleggsstonader.sak.infrastruktur.mocks.KodeverkServiceUtil.mockedKodeverkService
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.FaktaGrunnlagService
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.BarnetilsynEF
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.GeneriskFaktaGrunnlagTestUtil
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.PeriodeBarnetilsynEF
import no.nav.tilleggsstonader.sak.opplysninger.søknad.SøknadService
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.TypeUtdanning
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.Adresse
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.AktivitetAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.HovedytelseAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.SøknadFlytting
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.SøknadROAH
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.SøknadReiseTilSamling
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.ValgtAktivitet
import no.nav.tilleggsstonader.sak.opplysninger.søknad.flytting.ArbeidssøkerAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.flytting.Flyttetilbud
import no.nav.tilleggsstonader.sak.opplysninger.søknad.flytting.FlyttingDetaljer
import no.nav.tilleggsstonader.sak.opplysninger.søknad.flytting.SkjemaFlytting
import no.nav.tilleggsstonader.sak.opplysninger.søknad.flytting.UtgifterEgenFlytting
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.AktivitetReiseTilSamlingAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.Avreiseadresse
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.DrosjeInfo
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.OffentligTransportInfo
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.Reisemåte
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.Samling
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.SkjemaReiseTilSamling
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.TilleggsopplysningerAnnenAktivitet
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.UnntakFraOffentligTransport
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.AdresseOriginaltBostedAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.PeriodeMidlertidigBostedAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.ROAHAdresseAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.ROAHBarnOgSærligeBehovAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.ROAHReise
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.SkjemaROAH
import no.nav.tilleggsstonader.sak.util.FileUtil.assertFileJsonIsEqual
import no.nav.tilleggsstonader.sak.util.GrunnlagsdataUtil.lagFaktaGrunnlagPersonopplysninger
import no.nav.tilleggsstonader.sak.util.GrunnlagsdataUtil.lagGrunnlagsdata
import no.nav.tilleggsstonader.sak.util.GrunnlagsdataUtil.lagGrunnlagsdataBarn
import no.nav.tilleggsstonader.sak.util.GrunnlagsdataUtil.lagNavn
import no.nav.tilleggsstonader.sak.util.SøknadPassAvBarnUtil.lagBarnMedBarnepass
import no.nav.tilleggsstonader.sak.util.SøknadPassAvBarnUtil.lagDokumentasjon
import no.nav.tilleggsstonader.sak.util.SøknadPassAvBarnUtil.lagSkjemaPassAvBarn
import no.nav.tilleggsstonader.sak.util.SøknadPassAvBarnUtil.lagSøknadBarn
import no.nav.tilleggsstonader.sak.util.SøknadPassAvBarnUtil.søknadPassAvBarn
import no.nav.tilleggsstonader.sak.util.behandlingBarn
import no.nav.tilleggsstonader.sak.util.fagsak
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.math.BigDecimal
import java.time.LocalDate
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.Dokument as SøknadDokument
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.Dokumentasjon as SøknadDokumentasjon

internal class BehandlingFaktaServiceTest {
    val søknadService = mockk<SøknadService>()
    val barnService = mockk<BarnService>()
    val faktaArbeidOgOppholdMapper = FaktaArbeidOgOppholdMapper(mockedKodeverkService())
    val fagsakService = mockk<FagsakService>()
    val faktaGrunnlagService = mockk<FaktaGrunnlagService>()

    val service =
        BehandlingFaktaService(
            søknadService,
            barnService,
            faktaArbeidOgOppholdMapper,
            fagsakService,
            faktaGrunnlagService,
        )

    val behandlingId = BehandlingId.random()

    @BeforeEach
    fun setUp() {
        every { barnService.finnBarnPåBehandling(any()) } returns emptyList()
    }

    @Test
    fun `skal mappe søknad og grunnlag`() {
        val saksinformasjonAndreForeldre = GeneriskFaktaGrunnlagTestUtil.faktaGrunnlagBarnAnnenForelder(identBarn = "1")
        val personopplysninger = lagFaktaGrunnlagPersonopplysninger(barn = listOf(lagGrunnlagsdataBarn(alder = 0)))
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
            lagGrunnlagsdata(
                personopplysninger = personopplysninger,
                saksinformasjonAndreForeldre = listOf(saksinformasjonAndreForeldre),
            )
        every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns søknadPassAvBarn()
        val behandlingBarn =
            behandlingBarn(personIdent = "1", id = BarnId.fromString("60921c76-f8ef-4000-9824-f127a50a575e"))
        every { barnService.finnBarnPåBehandling(any()) } returns listOf(behandlingBarn)

        val fagsak = fagsak(stønadstype = Stønadstype.BARNETILSYN)

        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns fagsak

        val data = service.hentFakta(behandlingId)
        assertFileJsonIsEqual("vilkår/vilkårGrunnlagDto.json", data)
    }

    @Nested
    inner class FaktaBarnTest {
        @Test
        fun `skal samle EF-perioder uten duplikater og uten å eksponere forelderident`() {
            val periode = PeriodeBarnetilsynEF(fom = 1 januar 2026, tom = 31 januar 2026)
            val tidligerePeriode = PeriodeBarnetilsynEF(fom = 1 januar 2025, tom = 31 januar 2025)
            val efResultat =
                BarnetilsynEF(
                    perioder = listOf(periode),
                    hentetFom = 1 januar 2023,
                    hentetTom = 1 januar 2027,
                )
            val grunnlag =
                GeneriskFaktaGrunnlagTestUtil.faktaGrunnlagBarnAnnenForelder(
                    identBarn = "1",
                    annenForelder =
                        listOf(
                            GeneriskFaktaGrunnlagTestUtil
                                .faktaGrunnlagAnnenForelder(
                                    ident = "forelder-med-treff",
                                ).copy(barnetilsynEF = efResultat),
                            GeneriskFaktaGrunnlagTestUtil.faktaGrunnlagAnnenForelder(ident = "forelder-med-flere-perioder").copy(
                                barnetilsynEF = efResultat.copy(perioder = listOf(periode, tidligerePeriode)),
                            ),
                        ),
                )
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
                lagGrunnlagsdata(
                    personopplysninger =
                        lagFaktaGrunnlagPersonopplysninger(
                            barn = listOf(lagGrunnlagsdataBarn("1"), lagGrunnlagsdataBarn("2")),
                        ),
                    saksinformasjonAndreForeldre =
                        listOf(grunnlag, GeneriskFaktaGrunnlagTestUtil.faktaGrunnlagBarnAnnenForelder(identBarn = "2")),
                )
            every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns null
            every { barnService.finnBarnPåBehandling(any()) } returns
                listOf(behandlingBarn(personIdent = "1"), behandlingBarn(personIdent = "2"))

            val data = service.hentFaktaDtoForPassAvBarn(behandlingId = behandlingId)
            val resultat = data.barn[0].registergrunnlag.saksinformasjonAndreForeldre

            assertThat(resultat?.barnetilsynEF).isEqualTo(efResultat.copy(perioder = listOf(tidligerePeriode, periode)))
            assertThat(
                data.barn[1]
                    .registergrunnlag.saksinformasjonAndreForeldre
                    ?.barnetilsynEF,
            ).isNull()
            assertThat(jsonMapper.writeValueAsString(data)).doesNotContain("forelder-med-treff", "forelder-med-flere-perioder")
        }

        @Test
        fun `skal mappe søknadsgrunnlag for de barn som fantes i søknaden`() {
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
                lagGrunnlagsdata(
                    personopplysninger =
                        lagFaktaGrunnlagPersonopplysninger(
                            barn = listOf(lagGrunnlagsdataBarn("1"), lagGrunnlagsdataBarn("2")),
                        ),
                    saksinformasjonAndreForeldre =
                        listOf(GeneriskFaktaGrunnlagTestUtil.faktaGrunnlagBarnAnnenForelder(identBarn = "1")),
                )
            every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns
                søknadPassAvBarn(
                    barn = setOf(lagSøknadBarn(ident = "1")),
                )

            every { barnService.finnBarnPåBehandling(any()) } returns
                listOf(
                    behandlingBarn(personIdent = "1"),
                    behandlingBarn(personIdent = "2"),
                )

            val fagsak = fagsak(stønadstype = Stønadstype.BARNETILSYN)

            every { fagsakService.hentFagsakForBehandling(behandlingId) } returns fagsak

            val data = service.hentFakta(behandlingId) as BehandlingFaktaPassAvBarnDto

            assertThat(data.barn).hasSize(2)
            data.barn[0].let {
                assertThat(it.ident).isEqualTo("1")
                assertThat(it.søknadgrunnlag).isNotNull
            }
            data.barn[1].let {
                assertThat(it.ident).isEqualTo("2")
                assertThat(it.søknadgrunnlag).isNull()
            }
        }

        @Test
        fun `skal kaste feil hvis ikke alle barnen fra søknaden har grunnlagsdata`() {
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
                lagGrunnlagsdata(
                    personopplysninger =
                        lagFaktaGrunnlagPersonopplysninger(
                            barn = listOf(lagGrunnlagsdataBarn("1")),
                        ),
                )
            every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns
                søknadPassAvBarn(
                    barn =
                        setOf(
                            lagSøknadBarn(ident = "1"),
                            lagSøknadBarn(ident = "2"),
                            lagSøknadBarn(ident = "3"),
                        ),
                )

            val fagsak = fagsak(stønadstype = Stønadstype.BARNETILSYN)

            every { fagsakService.hentFagsakForBehandling(behandlingId) } returns fagsak

            assertThatThrownBy {
                service.hentFakta(behandlingId)
            }.hasMessage("Mangler grunnlagsdata for barn i søknad (2,3)")
        }

        @Test
        fun `hvis barnet er under 9 år så har man ikke fullført fjerdetrinn for å kunne automatisk prefylle delvilkår i frontend`() {
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
                lagGrunnlagsdata(
                    personopplysninger =
                        lagFaktaGrunnlagPersonopplysninger(
                            barn = listOf(lagGrunnlagsdataBarn("1")),
                        ),
                )
            val barnMedBarnepass = lagBarnMedBarnepass(startetIFemte = null, årsak = null)
            every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns
                søknadPassAvBarn(
                    barn = setOf(lagSøknadBarn(ident = "1", data = barnMedBarnepass)),
                )
            every { barnService.finnBarnPåBehandling(any()) } returns
                listOf(
                    behandlingBarn(personIdent = "1"),
                )

            val fagsak = fagsak(stønadstype = Stønadstype.BARNETILSYN)

            every { fagsakService.hentFagsakForBehandling(behandlingId) } returns fagsak

            val fakta = service.hentFakta(behandlingId) as BehandlingFaktaPassAvBarnDto

            assertThat(
                fakta.barn
                    .single()
                    .vilkårFakta.harFullførtFjerdetrinn,
            ).isEqualTo(JaNei.NEI)
        }

        @Test
        fun `hvis barnet er over 11 år så vet man ikke om barnet fullført fjerdetrinn`() {
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
                lagGrunnlagsdata(
                    personopplysninger =
                        lagFaktaGrunnlagPersonopplysninger(
                            barn = listOf(lagGrunnlagsdataBarn("1", fødselsdato = LocalDate.now().minusYears(11))),
                        ),
                )
            every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns
                søknadPassAvBarn(
                    barn = setOf(lagSøknadBarn(ident = "1")),
                )
            every { barnService.finnBarnPåBehandling(any()) } returns
                listOf(
                    behandlingBarn(personIdent = "1"),
                )

            val fagsak = fagsak(stønadstype = Stønadstype.BARNETILSYN)

            every { fagsakService.hentFagsakForBehandling(behandlingId) } returns fagsak

            val fakta = service.hentFakta(behandlingId) as BehandlingFaktaPassAvBarnDto

            assertThat(
                fakta.barn
                    .single()
                    .vilkårFakta.harFullførtFjerdetrinn,
            ).isNull()
        }
    }

    @Nested
    inner class FaktaDokumentasjonTest {
        @Test
        fun `skal mappe dokumentasjon`() {
            val dokumentasjon = lagDokumentasjon()
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
                lagGrunnlagsdata(
                    personopplysninger =
                        lagFaktaGrunnlagPersonopplysninger(
                            barn = emptyList(),
                        ),
                )
            every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns
                søknadPassAvBarn(
                    journalpostId = "journalpostId2",
                    barn = emptySet(),
                    data = lagSkjemaPassAvBarn(dokumentasjon = listOf(dokumentasjon)),
                )

            val fagsak = fagsak(stønadstype = Stønadstype.BARNETILSYN)

            every { fagsakService.hentFagsakForBehandling(behandlingId) } returns fagsak

            val fakta = service.hentFakta(behandlingId)

            assertThat(fakta.dokumentasjon?.journalpostId).contains("journalpostId2")
            with(fakta.dokumentasjon!!.dokumentasjon.single()) {
                assertThat(type).isEqualTo(dokumentasjon.type.tittel)
                assertThat(dokumenter.map { it.dokumentInfoId })
                    .containsExactlyElementsOf(dokumentasjon.dokumenter.map { it.dokumentInfoId })
                assertThat(identBarn).isNull()
            }
        }

        @Test
        fun `skal returnere returnere navnet på barnet hvis barnIdent finnes`() {
            val navn = lagNavn("Fornavn barn1")
            every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns
                lagGrunnlagsdata(
                    personopplysninger =
                        lagFaktaGrunnlagPersonopplysninger(
                            barn = listOf(lagGrunnlagsdataBarn("1", navn = navn)),
                        ),
                )
            val dokumentasjon = lagDokumentasjon(identBarn = "1")
            every { søknadService.hentSøknadPassAvBarn(behandlingId) } returns
                søknadPassAvBarn(
                    data = lagSkjemaPassAvBarn(dokumentasjon = listOf(dokumentasjon)),
                    barn = setOf(lagSøknadBarn(ident = "1")),
                )
            every { barnService.finnBarnPåBehandling(any()) } returns
                listOf(
                    behandlingBarn(personIdent = "1"),
                )

            val fagsak = fagsak(stønadstype = Stønadstype.BARNETILSYN)

            every { fagsakService.hentFagsakForBehandling(behandlingId) } returns fagsak

            val fakta = service.hentFakta(behandlingId)

            with(fakta.dokumentasjon!!.dokumentasjon.single()) {
                assertThat(type).isEqualTo("${dokumentasjon.type.tittel} - Fornavn barn1")
                assertThat(identBarn).isEqualTo("1")
            }
        }
    }

    @Test
    fun `skal mappe fakta for reise til samling`() {
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { søknadService.hentSøknadReiseTilSamling(behandlingId) } returns
            søknadReiseTilSamling(
                tilleggsopplysningerAnnenAktivitet = null,
                annenAktivitetTypeUtdanning = null,
            )

        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_TIL_SAMLING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseTilSamlingDto

        assertThat(fakta.samlinger).hasSize(2)
        assertThat(fakta.samlinger.first().fom).isEqualTo(12 februar 2026)
        assertThat(fakta.avreiseadresse?.adresseDetSkalReisesFra?.gateadresse).isEqualTo("Mimes vei 1")
        assertThat(fakta.avreiseadresse?.adresseDetSkalReisesFra?.postnummer).isEqualTo("5132")
        assertThat(fakta.avreiseadresse?.adresseDetSkalReisesFra?.poststed).isEqualTo("Nyborg")
        assertThat(
            fakta.samlinger
                .first()
                .reisemåte
                ?.hvilkeTransportmidlerBleBenyttet,
        ).containsExactly(Transportmiddel.DROSJE)
        assertThat(
            fakta.samlinger
                .first()
                .reisemåte
                ?.drosje
                ?.harTTKort,
        ).isEqualTo(JaNei.JA)

        // Begge tilleggsinput for "dekkes utgiften av andre" er null => ingen dekkesUtgiftenAvAndre
        assertThat(
            fakta.aktiviteter.aktivitet.søknadsgrunnlag
                ?.dekkesUtgiftenAvAndre,
        ).isNull()
    }

    @Test
    fun `skal mappe beskrivelse av nødvendig utstyr for hver samling`() {
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { søknadService.hentSøknadReiseTilSamling(behandlingId) } returns
            søknadReiseTilSamling(
                tilleggsopplysningerAnnenAktivitet = null,
                annenAktivitetTypeUtdanning = null,
                beskrivelserAvNødvendigUtstyr = listOf("Rullestol", "Oksygenutstyr"),
            )
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_TIL_SAMLING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseTilSamlingDto

        assertThat(
            fakta.samlinger.map {
                it.reisemåte?.unntakFraOffentligTransport?.beskrivelseAvNødvendigUtstyr
            },
        ).containsExactly("Rullestol", "Oksygenutstyr")
    }

    @Test
    fun `skal mappe dekkesUtgiftenAvAndre for reise til samling når kun tilleggsopplysninger er utfylt`() {
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { søknadService.hentSøknadReiseTilSamling(behandlingId) } returns
            søknadReiseTilSamling(
                tilleggsopplysningerAnnenAktivitet =
                    TilleggsopplysningerAnnenAktivitet(
                        erLærlingEllerLiknende = JaNei.JA,
                        fårDekketReise = JaNei.NEI,
                        erUnder25År = JaNei.JA,
                        måBetaleForReiseTilSkole = JaNei.NEI,
                    ),
                annenAktivitetTypeUtdanning = null,
            )
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_TIL_SAMLING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseTilSamlingDto

        val dekkesUtgiftenAvAndre =
            fakta.aktiviteter.aktivitet.søknadsgrunnlag
                ?.dekkesUtgiftenAvAndre
        assertThat(dekkesUtgiftenAvAndre?.typeUtdanning).isNull()
        assertThat(dekkesUtgiftenAvAndre?.lærling).isEqualTo(JaNei.JA)
        assertThat(dekkesUtgiftenAvAndre?.arbeidsgiverDekkerUtgift).isEqualTo(JaNei.NEI)
        assertThat(dekkesUtgiftenAvAndre?.erUnder25år).isEqualTo(JaNei.JA)
        assertThat(dekkesUtgiftenAvAndre?.betalerForReisenTilSkolenSelv).isEqualTo(JaNei.NEI)
        assertThat(dekkesUtgiftenAvAndre?.lønnetAktivitet).isEqualTo(JaNei.NEI)
    }

    @Test
    fun `skal mappe dekkesUtgiftenAvAndre for reise til samling når kun type utdanning er utfylt`() {
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { søknadService.hentSøknadReiseTilSamling(behandlingId) } returns
            søknadReiseTilSamling(
                tilleggsopplysningerAnnenAktivitet = null,
                annenAktivitetTypeUtdanning = AktivitetTypeUtdanning.VIDEREGÅENDE,
            )
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_TIL_SAMLING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseTilSamlingDto

        val dekkesUtgiftenAvAndre =
            fakta.aktiviteter.aktivitet.søknadsgrunnlag
                ?.dekkesUtgiftenAvAndre
        assertThat(dekkesUtgiftenAvAndre?.typeUtdanning).isEqualTo(TypeUtdanning.VIDEREGÅENDE)
        assertThat(dekkesUtgiftenAvAndre?.lærling).isNull()
        assertThat(dekkesUtgiftenAvAndre?.arbeidsgiverDekkerUtgift).isNull()
        assertThat(dekkesUtgiftenAvAndre?.erUnder25år).isNull()
        assertThat(dekkesUtgiftenAvAndre?.betalerForReisenTilSkolenSelv).isNull()
        assertThat(dekkesUtgiftenAvAndre?.lønnetAktivitet).isEqualTo(JaNei.NEI)
    }

    @Test
    fun `skal mappe dekkesUtgiftenAvAndre for reise til samling når både tilleggsopplysninger og type utdanning er utfylt`() {
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { søknadService.hentSøknadReiseTilSamling(behandlingId) } returns
            søknadReiseTilSamling(
                tilleggsopplysningerAnnenAktivitet =
                    TilleggsopplysningerAnnenAktivitet(
                        erLærlingEllerLiknende = JaNei.JA,
                        fårDekketReise = JaNei.JA,
                        erUnder25År = JaNei.NEI,
                        måBetaleForReiseTilSkole = JaNei.JA,
                    ),
                annenAktivitetTypeUtdanning = AktivitetTypeUtdanning.OPPLÆRING_FOR_VOKSNE,
            )
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_TIL_SAMLING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseTilSamlingDto

        val dekkesUtgiftenAvAndre =
            fakta.aktiviteter.aktivitet.søknadsgrunnlag
                ?.dekkesUtgiftenAvAndre
        assertThat(dekkesUtgiftenAvAndre?.typeUtdanning).isEqualTo(TypeUtdanning.OPPLÆRING_FOR_VOKSNE)
        assertThat(dekkesUtgiftenAvAndre?.lærling).isEqualTo(JaNei.JA)
        assertThat(dekkesUtgiftenAvAndre?.arbeidsgiverDekkerUtgift).isEqualTo(JaNei.JA)
        assertThat(dekkesUtgiftenAvAndre?.erUnder25år).isEqualTo(JaNei.NEI)
        assertThat(dekkesUtgiftenAvAndre?.betalerForReisenTilSkolenSelv).isEqualTo(JaNei.JA)
        assertThat(dekkesUtgiftenAvAndre?.lønnetAktivitet).isEqualTo(JaNei.NEI)
    }

    @ParameterizedTest
    @EnumSource(AktivitetTypeUtdanning::class)
    fun `skal mappe alle verdier av AktivitetTypeUtdanning til riktig TypeUtdanning`(kildeVerdi: AktivitetTypeUtdanning) {
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { søknadService.hentSøknadReiseTilSamling(behandlingId) } returns
            søknadReiseTilSamling(
                tilleggsopplysningerAnnenAktivitet = null,
                annenAktivitetTypeUtdanning = kildeVerdi,
            )
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_TIL_SAMLING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseTilSamlingDto

        val typeUtdanning =
            fakta.aktiviteter.aktivitet.søknadsgrunnlag
                ?.dekkesUtgiftenAvAndre
                ?.typeUtdanning
        assertThat(typeUtdanning).isEqualTo(TypeUtdanning.valueOf(kildeVerdi.name))
    }

    /**
     * Bygger en [SøknadReiseTilSamling] med fast innhold for samlinger/avreiseadresse,
     * men konfigurerbare tilleggsinput for "dekkes utgiften av andre"-mappingen.
     */
    private fun søknadReiseTilSamling(
        tilleggsopplysningerAnnenAktivitet: TilleggsopplysningerAnnenAktivitet?,
        annenAktivitetTypeUtdanning: AktivitetTypeUtdanning?,
        beskrivelserAvNødvendigUtstyr: List<String?> = listOf(null, null),
    ) = SøknadReiseTilSamling(
        journalpostId = "journalpostId",
        mottattTidspunkt = java.time.LocalDateTime.now(),
        språk = no.nav.tilleggsstonader.kontrakter.felles.Språkkode.NB,
        sporbar = Sporbar(),
        data =
            SkjemaReiseTilSamling(
                hovedytelse =
                    HovedytelseAvsnitt(
                        hovedytelse = listOf(Hovedytelse.AAP),
                        harNedsattArbeidsevne = null,
                        arbeidOgOpphold = null,
                    ),
                aktivitet =
                    AktivitetReiseTilSamlingAvsnitt(
                        aktiviteter = listOf(ValgtAktivitet(id = "1", label = "Tiltak")),
                        annenAktivitet = AnnenAktivitetType.TILTAK,
                        lønnetAktivitet = JaNei.NEI,
                        tilleggsopplysningerAnnenAktivitet = tilleggsopplysningerAnnenAktivitet,
                        annenAktivitetTypeUtdanning = annenAktivitetTypeUtdanning,
                    ),
                samlinger =
                    listOf(
                        Samling(
                            fom = 12 februar 2026,
                            tom = 14 februar 2026,
                            erObligatorisk = JaNei.JA,
                            adresse =
                                Adresse(
                                    gyldigFraOgMed = null,
                                    adresse = "Mimes vei 1",
                                    postnummer = "5132",
                                    poststed = "Nyborg",
                                    landkode = "NO",
                                ),
                            antallKilometerEnVei = "42",
                            reisemåte =
                                Reisemåte(
                                    hvilkeTransportmidlerBleBenyttet = listOf(Transportmiddel.DROSJE),
                                    unntakFraOffentligTransport =
                                        beskrivelserAvNødvendigUtstyr[0]?.let(::unntakFraOffentligTransport),
                                    unntakFraPrivatBil = null,
                                    offentligTransport = null,
                                    privatBil = null,
                                    drosje = DrosjeInfo(harTTKort = JaNei.JA),
                                ),
                        ),
                        Samling(
                            fom = 10 mars 2026,
                            tom = 12 mars 2026,
                            erObligatorisk = JaNei.JA,
                            adresse =
                                Adresse(
                                    gyldigFraOgMed = null,
                                    adresse = "Mimes vei 1",
                                    postnummer = "5132",
                                    poststed = "Nyborg",
                                    landkode = "NO",
                                ),
                            antallKilometerEnVei = "42",
                            reisemåte =
                                beskrivelserAvNødvendigUtstyr[1]?.let { beskrivelse ->
                                    Reisemåte(
                                        hvilkeTransportmidlerBleBenyttet = null,
                                        unntakFraOffentligTransport = unntakFraOffentligTransport(beskrivelse),
                                        unntakFraPrivatBil = null,
                                        offentligTransport = null,
                                        privatBil = null,
                                        drosje = null,
                                    )
                                },
                        ),
                    ),
                avreiseadresse =
                    Avreiseadresse(
                        skalReiseFraFolkeregistrertAdresse = JaNei.JA,
                        adresseDetSkalReisesFra =
                            Adresse(
                                gyldigFraOgMed = null,
                                adresse = "Mimes vei 1",
                                postnummer = "5132",
                                poststed = "Nyborg",
                                landkode = "NO",
                            ),
                    ),
                dokumentasjon = emptyList(),
            ),
    )

    private fun unntakFraOffentligTransport(beskrivelse: String) =
        UnntakFraOffentligTransport(
            årsaker = null,
            leveringOgHentingIBarnehage = null,
            beskrivelseAvNødvendigUtstyr = beskrivelse,
        )

    @Test
    fun `skal mappe minimal fakta for reise ved oppstart, avslutning og hjemreise`() {
        every { søknadService.hentSøknadROAH(behandlingId) } returns null
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseOppstartAvslutningHjemreiseDto

        assertThat(fakta.søknadMottattTidspunkt).isNull()
        assertThat(fakta.hovedytelse).isNull()
        assertThat(fakta.dokumentasjon).isNull()
        assertThat(fakta.aktivitet).isNull()
        assertThat(fakta.adresser).isNull()
        assertThat(fakta.barnOgSærligeBehov).isNull()
        assertThat(fakta.reiser).isEmpty()
        assertThat(fakta.arena?.vedtakTom).isEqualTo(1 januar 2024)
    }

    @Test
    fun `skal mappe lagrede ROAH-opplysninger uten å miste nullverdier eller berike barnereferanser`() {
        val søknad =
            SøknadROAH(
                journalpostId = "roah-journalpost",
                mottattTidspunkt = (2 mars 2026).atTime(12, 0),
                språk = Språkkode.NB,
                data =
                    SkjemaROAH(
                        hovedytelse = HovedytelseAvsnitt(listOf(Hovedytelse.AAP), null, null),
                        aktivitet =
                            AktivitetAvsnitt(
                                aktiviteter = listOf(ValgtAktivitet("aktivitet-1", "Tiltak")),
                                annenAktivitet = AnnenAktivitetType.TILTAK,
                                lønnetAktivitet = JaNei.NEI,
                            ),
                        adresser =
                            ROAHAdresseAvsnitt(
                                måBoBorteHjemmefra = JaNei.JA,
                                periodeMidlertidigBosted = PeriodeMidlertidigBostedAvsnitt(3 mars 2026, null),
                                adresseOriginaltBosted =
                                    AdresseOriginaltBostedAvsnitt(
                                        skalReiseFraFolkeregistrertAdresse = JaNei.NEI,
                                        adresseOriginaltBosted = Adresse(null, "Testgata 1", "0001", "Teststed", "NOR"),
                                    ),
                                adresseMidlertidigBosted = Adresse(null, "Testveien 2", null, null, "SWE"),
                            ),
                        barnOgSærligeBehov =
                            ROAHBarnOgSærligeBehovAvsnitt(
                                harBarnUnder18SomHarFlyttetMed = JaNei.JA,
                                hvilkeBarnFlytterMed = listOf("barn-1"),
                                harBarnHjemmeUnder4Klasse = JaNei.NEI,
                                harSærligeBehovForFlereHjemreiser = JaNei.JA,
                            ),
                        reiser =
                            listOf(
                                ROAHReise(
                                    typeReise = ROAHTypeReise.OPPSTART,
                                    fom = 3 mars 2026,
                                    tom = null,
                                    reisemåte =
                                        Reisemåte(
                                            hvilkeTransportmidlerBleBenyttet = listOf(Transportmiddel.OFFENTLIG_TRANSPORT),
                                            unntakFraOffentligTransport = null,
                                            unntakFraPrivatBil = null,
                                            offentligTransport = OffentligTransportInfo("1200"),
                                            privatBil = null,
                                            drosje = null,
                                        ),
                                ),
                                ROAHReise(null, null, null, null),
                            ),
                        dokumentasjon =
                            listOf(
                                SøknadDokumentasjon(
                                    type = Vedleggstype.UTGIFTER_ROAH,
                                    dokumenter = listOf(SøknadDokument("roah-dokument")),
                                    identBarn = "barn-1",
                                ),
                            ),
                    ),
            )
        every { søknadService.hentSøknadROAH(behandlingId) } returns søknad
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaReiseOppstartAvslutningHjemreiseDto

        assertThat(fakta.søknadMottattTidspunkt).isEqualTo(søknad.mottattTidspunkt)
        assertThat(fakta.hovedytelse?.søknadsgrunnlag?.hovedytelse).containsExactly(Hovedytelse.AAP)
        assertThat(fakta.aktivitet?.søknadsgrunnlag?.aktiviteter).containsExactly("Tiltak")
        assertThat(fakta.aktivitet?.søknadsgrunnlag?.annenAktivitet).isEqualTo(AnnenAktivitetType.TILTAK)
        assertThat(fakta.aktivitet?.søknadsgrunnlag?.lønnetAktivitet).isEqualTo(JaNei.NEI)
        assertThat(fakta.adresser?.måBoBorteHjemmefra).isEqualTo(JaNei.JA)
        assertThat(fakta.adresser?.periodeMidlertidigBosted?.fomFlyttedato).isEqualTo(3 mars 2026)
        assertThat(fakta.adresser?.periodeMidlertidigBosted?.tomFlyttedato).isNull()
        assertThat(fakta.adresser?.adresseOriginaltBosted?.skalReiseFraFolkeregistrertAdresse).isEqualTo(JaNei.NEI)
        assertThat(fakta.adresser?.adresseOriginaltBosted?.adresseOriginaltBosted)
            .isEqualTo(FaktaAdresse("Testgata 1", "0001", "Teststed", "NOR"))
        assertThat(fakta.adresser?.adresseMidlertidigBosted)
            .isEqualTo(FaktaAdresse("Testveien 2", null, null, "SWE"))
        assertThat(fakta.barnOgSærligeBehov)
            .isEqualTo(FaktaROAHBarnOgSærligeBehov(JaNei.JA, listOf("barn-1"), JaNei.NEI, JaNei.JA))
        assertThat(fakta.reiser).hasSize(2)
        assertThat(fakta.reiser.first().typeReise).isEqualTo(ROAHTypeReise.OPPSTART)
        assertThat(fakta.reiser.first().fom).isEqualTo(3 mars 2026)
        assertThat(fakta.reiser.first().tom).isNull()
        assertThat(
            fakta.reiser
                .first()
                .reisemåte
                ?.hvilkeTransportmidlerBleBenyttet,
        ).containsExactly(Transportmiddel.OFFENTLIG_TRANSPORT)
        assertThat(
            fakta.reiser
                .first()
                .reisemåte
                ?.offentligTransport
                ?.totalUtgifterOffentligTransport,
        ).isEqualTo("1200")
        assertThat(fakta.reiser.last()).isEqualTo(FaktaROAHReise(null, null, null, null))
        assertThat(fakta.dokumentasjon?.journalpostId).isEqualTo("roah-journalpost")
        assertThat(
            fakta.dokumentasjon
                ?.dokumentasjon
                ?.single()
                ?.type,
        ).isEqualTo(Vedleggstype.UTGIFTER_ROAH.tittel)
        assertThat(
            fakta.dokumentasjon
                ?.dokumentasjon
                ?.single()
                ?.dokumenter,
        ).containsExactly(Dokument("roah-dokument"))
        assertThat(fakta.arena?.vedtakTom).isEqualTo(1 januar 2024)
    }

    @Test
    fun `skal mappe minimal fakta for flytting`() {
        every { søknadService.hentSøknadFlytting(behandlingId) } returns null
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.FLYTTING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaFlyttingDto

        assertThat(fakta.søknadMottattTidspunkt).isNull()
        assertThat(fakta.hovedytelse?.søknadsgrunnlag).isNull()
        assertThat(fakta.dokumentasjon).isNull()
    }

    @Test
    fun `skal mappe innsendte flytteopplysninger`() {
        val flyttingDetaljer =
            FlyttingDetaljer(
                årsak = Flytteårsak.AKTIVITET,
                flyttedato = 1 februar 2026,
                adresse =
                    Adresse(
                        gyldigFraOgMed = null,
                        adresse = "Gate 1",
                        postnummer = "0001",
                        poststed = "Oslo",
                        landkode = "NOR",
                    ),
                flyttemåte = Flyttemåte.FLYTTEBYRÅ,
                utgifterDekketPåAnnenMåte = UtgifterDekketPåAnnenMåte.NEI,
                utgifterEgenFlytting = null,
                flyttetilbud =
                    listOf(
                        Flyttetilbud(navn = "Byrå 1", beløp = BigDecimal("1000.50")),
                        Flyttetilbud(navn = "Byrå 2", beløp = BigDecimal("900")),
                    ),
                skalFlytteFraFolkeregistrertAdresse = JaNei.NEI,
                adresseDetSkalFlyttesFra =
                    Adresse(
                        gyldigFraOgMed = null,
                        adresse = "Hjemveien 2",
                        postnummer = "0002",
                        poststed = "Oslo",
                        landkode = "NOR",
                    ),
            )
        val søknad =
            SøknadFlytting(
                journalpostId = "journalpostId",
                mottattTidspunkt = (1 januar 2026).atStartOfDay(),
                språk = Språkkode.NB,
                data =
                    SkjemaFlytting(
                        hovedytelse =
                            HovedytelseAvsnitt(
                                hovedytelse = listOf(Hovedytelse.AKTIVITETSPENGER),
                                harNedsattArbeidsevne = null,
                                arbeidOgOpphold = null,
                            ),
                        arbeidssøker = ArbeidssøkerAvsnitt(JaNei.NEI),
                        flyttingDetaljer = flyttingDetaljer,
                        dokumentasjon =
                            listOf(
                                SøknadDokumentasjon(
                                    type = Vedleggstype.TILBUD_FLYTTEBYRÅ_1,
                                    dokumenter = listOf(SøknadDokument("dokumentInfoId")),
                                ),
                            ),
                    ),
            )
        every { søknadService.hentSøknadFlytting(behandlingId) } returns søknad
        every { faktaGrunnlagService.hentGrunnlagsdata(behandlingId) } returns lagGrunnlagsdata()
        every { fagsakService.hentFagsakForBehandling(behandlingId) } returns
            fagsak(stønadstype = Stønadstype.FLYTTING_TSO)

        val fakta = service.hentFakta(behandlingId) as BehandlingFaktaFlyttingDto

        assertThat(fakta.hovedytelse?.søknadsgrunnlag?.hovedytelse)
            .containsExactly(Hovedytelse.AKTIVITETSPENGER)
        assertThat(fakta.flyttingDetaljer).isEqualTo(
            FaktaFlyttingDetaljer(
                årsak = Flytteårsak.AKTIVITET,
                flyttedato = 1 februar 2026,
                adresse =
                    FaktaAdresse(
                        gateadresse = "Gate 1",
                        postnummer = "0001",
                        poststed = "Oslo",
                        landkode = "NOR",
                    ),
                flyttemåte = Flyttemåte.FLYTTEBYRÅ,
                utgifterDekketPåAnnenMåte = UtgifterDekketPåAnnenMåte.NEI,
                utgifterEgenFlytting = null,
                flyttetilbud =
                    listOf(
                        FaktaFlyttetilbud(navn = "Byrå 1", beløp = BigDecimal("1000.50")),
                        FaktaFlyttetilbud(navn = "Byrå 2", beløp = BigDecimal("900")),
                    ),
                skalFlytteFraFolkeregistrertAdresse = JaNei.NEI,
                adresseDetSkalFlyttesFra =
                    FaktaAdresse(
                        gateadresse = "Hjemveien 2",
                        postnummer = "0002",
                        poststed = "Oslo",
                        landkode = "NOR",
                    ),
            ),
        )
        assertThat(fakta.dokumentasjon?.journalpostId).isEqualTo("journalpostId")
        assertThat(fakta.dokumentasjon?.dokumentasjon)
            .containsExactly(
                Dokumentasjon(
                    type = Vedleggstype.TILBUD_FLYTTEBYRÅ_1.tittel,
                    dokumenter = listOf(Dokument("dokumentInfoId")),
                ),
            )

        val søknadMedEgenFlytting =
            søknad.copy(
                data =
                    søknad.data.copy(
                        flyttingDetaljer =
                            flyttingDetaljer.copy(
                                flyttemåte = Flyttemåte.FLYTTER_SELV,
                                utgifterEgenFlytting =
                                    UtgifterEgenFlytting(
                                        avstand = BigDecimal("10"),
                                        drivstoffType = DrivstoffType.BENSIN,
                                        hengerleie = null,
                                        leiebil = null,
                                        bom = null,
                                        parkering = null,
                                        ferje = null,
                                        annet = null,
                                    ),
                                flyttetilbud = null,
                            ),
                    ),
            )
        every { søknadService.hentSøknadFlytting(behandlingId) } returns søknadMedEgenFlytting

        val faktaMedEgenFlytting = service.hentFakta(behandlingId) as BehandlingFaktaFlyttingDto

        assertThat(faktaMedEgenFlytting.flyttingDetaljer?.utgifterEgenFlytting?.drivstoffType)
            .isEqualTo(DrivstoffType.BENSIN)
    }
}
