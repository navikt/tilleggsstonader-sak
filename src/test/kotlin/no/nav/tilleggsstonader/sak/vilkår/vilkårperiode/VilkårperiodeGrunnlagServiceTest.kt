package no.nav.tilleggsstonader.sak.vilkår.vilkårperiode

import io.mockk.every
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.ytelse.EnsligForsørgerStønadstype
import no.nav.tilleggsstonader.kontrakter.ytelse.ResultatKilde
import no.nav.tilleggsstonader.kontrakter.ytelse.TypeYtelsePeriode
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePeriode
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePerioderDto
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePerioderRequest
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.feil.Feil
import no.nav.tilleggsstonader.libs.test.assertions.catchThrowableOfType
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingRepository
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.opplysninger.aktivitet.ArenaKontraktUtil
import no.nav.tilleggsstonader.sak.opplysninger.aktivitet.RegisterAktivitetClient
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelsePerioderUtil.ytelsePerioderDto
import no.nav.tilleggsstonader.sak.util.BrukerContextUtil
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.tilFørsteDagIMåneden
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.aktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperioder
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.GrunnlagAktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.HentetInformasjon
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.PeriodeGrunnlagYtelse
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.PeriodeGrunnlagYtelse.YtelseSubtype
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.VilkårperioderGrunnlag
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.VilkårperioderGrunnlagDomain
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.VilkårperioderGrunnlagRepository
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.grunnlagYtelseOk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class VilkårperiodeGrunnlagServiceTest : CleanDatabaseIntegrationTest() {
    @Autowired
    lateinit var behandlingRepository: BehandlingRepository

    @Autowired
    lateinit var vilkårperiodeGrunnlagService: VilkårperiodeGrunnlagService

    @Autowired
    lateinit var vilkårperioderGrunnlagRepository: VilkårperioderGrunnlagRepository

    @Autowired
    lateinit var registerAktivitetClient: RegisterAktivitetClient

    val ingenVilkårperioder = Vilkårperioder(emptyList(), emptyList())

    @ParameterizedTest
    @EnumSource(value = Stønadstype::class, names = ["FLYTTING_TSR", "REISE_ARBEID"])
    fun `skal lagre arbeidssøkerperioder med faktiske datoer`(stønadstype: Stønadstype) {
        every { ytelseClient.hentYtelser(any()) } answers {
            val request = firstArg<YtelsePerioderRequest>()
            assertThat(request.typer).containsExactly(TypeYtelsePeriode.ARBEIDSSØKER)
            YtelsePerioderDto(
                perioder =
                    listOf(
                        YtelsePeriode.Arbeidssøker(request.fom.minusDays(10), request.fom),
                        YtelsePeriode.Arbeidssøker(request.tom, null),
                    ),
                kildeResultat = listOf(YtelsePerioderDto.KildeResultatYtelse(TypeYtelsePeriode.ARBEIDSSØKER, ResultatKilde.OK)),
                perioderHentetFom = request.fom,
                perioderHentetTom = request.tom,
            )
        }
        val behandling = testoppsettService.opprettBehandlingMedFagsak(stønadstype = stønadstype)

        val grunnlag = requireNotNull(vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder))

        assertThat(grunnlag.ytelse.perioder).containsExactly(
            PeriodeGrunnlagYtelse.Arbeidssøker(grunnlag.hentetInformasjon.fom.minusDays(10), grunnlag.hentetInformasjon.fom),
            PeriodeGrunnlagYtelse.Arbeidssøker(grunnlag.hentetInformasjon.tom, null),
        )
        assertThat(vilkårperioderGrunnlagRepository.findByIdOrThrow(behandling.id).grunnlag).isEqualTo(grunnlag)
    }

    @Test
    internal fun `skal lagre ned grunnlagsadata på aktiviteter når man henter vilkårsperioder`() {
        val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())

        assertThat(vilkårperioderGrunnlagRepository.findByBehandlingId(behandling.id)).isNull()

        val response = vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)

        assertThat(vilkårperioderGrunnlagRepository.findByBehandlingId(behandling.id)!!.grunnlag)
            .isEqualTo(
                response,
            )
        assertThat(response!!.aktivitet.aktiviteter).isNotEmpty
        assertThat(response.ytelse.perioder).isNotEmpty
    }

    @Test
    internal fun `skal ikke lagre ned grunnlagsadata for behandling som ikke er redigerbar`() {
        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(behandling(status = BehandlingStatus.FERDIGSTILT))

        vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)

        assertThat(vilkårperioderGrunnlagRepository.findByBehandlingId(behandling.id)).isNull()
    }

    @Test
    fun `skal kun ta med aktiviteter som er stønadsberettiget i grunnlaget`() {
        val idStønadsberettiget = "1"
        every {
            registerAktivitetClient.hentAktiviteter(any(), any(), any())
        } returns
            listOf(
                ArenaKontraktUtil.aktivitetArenaDto(id = idStønadsberettiget, erStønadsberettiget = true),
                ArenaKontraktUtil.aktivitetArenaDto(id = "2", erStønadsberettiget = false),
            )

        val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())
        vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)

        val grunnlag = vilkårperioderGrunnlagRepository.findByBehandlingId(behandling.id)
        assertThat(
            grunnlag!!
                .grunnlag.aktivitet.aktiviteter
                .map { it.id },
        ).hasSize(1)
            .contains(idStønadsberettiget)
    }

    @Test
    fun `veileder skal ikke hentes då det opprettes grunnlag når behandlingStatus=OPPRETTET`() {
        val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())

        val exception =
            catchThrowableOfType<ApiFeil> {
                BrukerContextUtil.testWithBrukerContext(groups = listOf(rolleConfig.veilederRolle)) {
                    vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)
                }
            }
        assertThat(exception.feil).contains("Behandlingen er ikke påbegynt")
    }

    @Test
    fun `veileder skal ikke kunne hente behandlingen hvis statusen er annet enn UTREDES`() {
        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(behandling(status = BehandlingStatus.UTREDES))

        val exception =
            catchThrowableOfType<ApiFeil> {
                BrukerContextUtil.testWithBrukerContext(groups = listOf(rolleConfig.veilederRolle)) {
                    vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)
                }
            }
        assertThat(exception.feil).contains("Behandlingen er ikke påbegynt")
    }

    @Test
    fun `saksbehandler skal kunne opprette grunnlag hvis behandlingStatus=OPPRETTET`() {
        val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())

        BrukerContextUtil.testWithBrukerContext(groups = listOf(rolleConfig.saksbehandlerRolle)) {
            vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)
        }
    }

    @Test
    fun `skal ta ta med ferdig avklarte perioder fra AAP som grunnlag`() {
        val nesteDag = LocalDate.now().plusDays(1) // for å få 2 ulike AAP-perioder
        every {
            ytelseClient.hentYtelser(any())
            ytelseClient.hentYtelser(any())
        } returns
            ytelsePerioderDto(
                perioder =
                    listOf(
                        YtelsePeriode.AAP(fom = LocalDate.now(), tom = LocalDate.now(), aapErFerdigAvklart = false),
                        YtelsePeriode.AAP(fom = nesteDag, tom = nesteDag, aapErFerdigAvklart = true),
                        YtelsePeriode.EnsligForsørger(
                            fom = LocalDate.now(),
                            tom = LocalDate.now(),
                            ensligForsørgerStønadstype = EnsligForsørgerStønadstype.OVERGANGSSTØNAD,
                            erNyttRegelverk2026 = false,
                        ),
                    ),
                kildeResultat = emptyList(),
            )

        val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())
        vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)

        val grunnlag = vilkårperioderGrunnlagRepository.findByBehandlingId(behandling.id)
        val perioder = grunnlag!!.grunnlag.ytelse.perioder
        assertThat(perioder).containsExactlyInAnyOrder(
            PeriodeGrunnlagYtelse.AAP(fom = LocalDate.now(), tom = LocalDate.now()),
            PeriodeGrunnlagYtelse.AAP(
                fom = nesteDag,
                tom = nesteDag,
                subtype = YtelseSubtype.AAP_FERDIG_AVKLART,
            ),
            PeriodeGrunnlagYtelse.EnsligForsørger(
                fom = LocalDate.now(),
                tom = LocalDate.now(),
                subtype = YtelseSubtype.OVERGANGSSTØNAD,
                erNyttRegelverk2026 = false,
            ),
        )
    }

    @Test
    fun `skal ikke ta med EF perioder med barnetilsyn som grunnlag`() {
        every {
            ytelseClient.hentYtelser(any())
        } returns
            ytelsePerioderDto(
                perioder =
                    listOf(
                        YtelsePeriode.AAP(fom = LocalDate.now(), tom = LocalDate.now(), aapErFerdigAvklart = false),
                        YtelsePeriode.EnsligForsørger(
                            fom = LocalDate.now(),
                            tom = LocalDate.now(),
                            ensligForsørgerStønadstype = EnsligForsørgerStønadstype.BARNETILSYN,
                            erNyttRegelverk2026 = false,
                        ),
                        YtelsePeriode.EnsligForsørger(
                            fom = LocalDate.now(),
                            tom = LocalDate.now(),
                            ensligForsørgerStønadstype = EnsligForsørgerStønadstype.SKOLEPENGER,
                            erNyttRegelverk2026 = false,
                        ),
                        YtelsePeriode.EnsligForsørger(
                            fom = LocalDate.now(),
                            tom = LocalDate.now(),
                            ensligForsørgerStønadstype = EnsligForsørgerStønadstype.OVERGANGSSTØNAD,
                            erNyttRegelverk2026 = false,
                        ),
                    ),
                kildeResultat = emptyList(),
            )

        val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling())
        vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)

        val grunnlag = vilkårperioderGrunnlagRepository.findByBehandlingId(behandling.id)
        val perioder = grunnlag!!.grunnlag.ytelse.perioder
        assertThat(perioder).containsExactlyInAnyOrder(
            PeriodeGrunnlagYtelse.AAP(fom = LocalDate.now(), tom = LocalDate.now()),
            PeriodeGrunnlagYtelse.EnsligForsørger(
                fom = LocalDate.now(),
                tom = LocalDate.now(),
                subtype = YtelseSubtype.SKOLEPENGER,
                erNyttRegelverk2026 = false,
            ),
            PeriodeGrunnlagYtelse.EnsligForsørger(
                fom = LocalDate.now(),
                tom = LocalDate.now(),
                subtype = YtelseSubtype.OVERGANGSSTØNAD,
                erNyttRegelverk2026 = false,
            ),
        )
    }

    @Nested
    inner class DatoGrunnlagHentetFraOgMed {
        @Test
        fun `skal bruke opprettet tid hvis den er før vilkårperiode`() {
            val dato3DagerSiden = LocalDate.now().minusDays(3)
            val behandling = behandling(opprettetTid = dato3DagerSiden.atTime(3, 0))
            val vilkårperioder = Vilkårperioder(emptyList(), listOf(aktivitet()))
            testoppsettService.opprettBehandlingMedFagsak(behandling)

            val grunnlagFom = hentGrunnlagFom(behandling, vilkårperioder)

            val grunnlagAntallMånederBakITiden = Stønadstype.BARNETILSYN.grunnlagAntallMånederBakITiden.toLong()
            assertThat(grunnlagFom)
                .isEqualTo(dato3DagerSiden.minusMonths(grunnlagAntallMånederBakITiden).tilFørsteDagIMåneden())
        }

        @Test
        fun `skal bruke fom i vilkårperiode hvis den er før opprettet tid`() {
            val dato1ÅrSiden = LocalDate.now().minusYears(1)
            val behandling = behandling()
            testoppsettService.opprettBehandlingMedFagsak(behandling)
            val aktivitet = aktivitet(fom = dato1ÅrSiden, tom = dato1ÅrSiden)
            val vilkårperioder = Vilkårperioder(emptyList(), listOf(aktivitet))

            val grunnlagFom = hentGrunnlagFom(behandling, vilkårperioder)

            assertThat(grunnlagFom).isEqualTo(dato1ÅrSiden)
        }

        private fun hentGrunnlagFom(
            behandling: Behandling,
            vilkårperioder: Vilkårperioder,
        ): LocalDate =
            vilkårperiodeGrunnlagService
                .hentEllerOpprettGrunnlag(behandling.id, vilkårperioder)!!
                .hentetInformasjon.fom
    }

    @Nested
    inner class OppdaterGrunnlag {
        @Test
        fun `skal kunne oppdatere grunnlaget når en behandling redigerbar og i riktig steg`() {
            every {
                registerAktivitetClient.hentAktiviteter(any(), any(), any())
            } answers {
                listOf(ArenaKontraktUtil.aktivitetArenaDto(id = "1", erStønadsberettiget = true))
            } andThenAnswer {
                listOf(ArenaKontraktUtil.aktivitetArenaDto(id = "2", erStønadsberettiget = true))
            }

            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling(steg = StegType.INNGANGSVILKÅR))
            val grunnlag = vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)!!
            val grunnlag2 = vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)!!

            BrukerContextUtil.testWithBrukerContext(groups = listOf(rolleConfig.saksbehandlerRolle)) {
                vilkårperiodeGrunnlagService.oppdaterGrunnlag(behandling.id)
            }

            val grunnlag3 = vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)!!

            assertThat(grunnlag.aktivitet.aktiviteter.map { it.id }).containsExactly("1")
            assertThat(grunnlag2.aktivitet.aktiviteter.map { it.id }).containsExactly("1")

            // Oppdatert grunnlag inneholder kun id=2
            assertThat(grunnlag3.aktivitet.aktiviteter.map { it.id }).containsExactly("2")
        }

        @Test
        fun `skal bruke tidligere hentet informasjon sin fom og bruke tom fra dagens dato`() {
            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling(steg = StegType.INNGANGSVILKÅR))
            val fomFørsteGangHentet = LocalDate.now().minusYears(3).minusDays(1)
            behandling.let {
                val hentetInformasjon =
                    HentetInformasjon(fom = fomFørsteGangHentet, tom = LocalDate.now(), LocalDateTime.now())
                val aktivitet = GrunnlagAktivitet(emptyList())
                val grunnlag = VilkårperioderGrunnlag(aktivitet, grunnlagYtelseOk(emptyList()), hentetInformasjon)
                vilkårperioderGrunnlagRepository.insert(VilkårperioderGrunnlagDomain(it.id, grunnlag))
            }
            BrukerContextUtil.testWithBrukerContext("beh1", listOf(rolleConfig.saksbehandlerRolle)) {
                vilkårperiodeGrunnlagService.oppdaterGrunnlag(behandling.id)
            }
            with(vilkårperioderGrunnlagRepository.findByIdOrThrow(behandling.id)) {
                assertThat(sporbar.opprettetAv).isEqualTo("VL")
                assertThat(sporbar.endret.endretAv).isEqualTo("beh1")
                assertThat(grunnlag.hentetInformasjon.fom).isEqualTo(fomFørsteGangHentet)
                assertThat(grunnlag.hentetInformasjon.tom)
                    .isEqualTo(YearMonth.now().plusYears(1).atEndOfMonth())
            }
        }

        @Test
        fun `skal kunne hente grunnlagsdata i førstegangsbehandlinger fra annet dato`() {
            val henteFom = LocalDate.of(2023, 1, 1)

            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling(steg = StegType.INNGANGSVILKÅR))
            vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)

            vilkårperiodeGrunnlagService.oppdaterGrunnlag(behandling.id, henteFom)
            val grunnlag = vilkårperiodeGrunnlagService.hentEllerOpprettGrunnlag(behandling.id, ingenVilkårperioder)

            assertThat(grunnlag!!.hentetInformasjon.fom).isEqualTo(henteFom)
        }

        @Test
        fun `skal ikke kunne oppdatere dataen når behandlingen har feil steg`() {
            val behandling = testoppsettService.opprettBehandlingMedFagsak(behandling(steg = StegType.VILKÅR))
            val feil =
                org.junit.jupiter.api
                    .assertThrows<Feil> { vilkårperiodeGrunnlagService.oppdaterGrunnlag(behandling.id) }
            assertThat(feil.message)
                .isEqualTo("Kan ikke oppdatere grunnlag når behandlingen er i annet steg enn vilkår.")
        }

        @Test
        fun `skal ikke kunne oppdatere dataen når behandlingen er låst`() {
            val behandling =
                testoppsettService.opprettBehandlingMedFagsak(behandling(status = BehandlingStatus.FERDIGSTILT))
            val feil =
                org.junit.jupiter.api
                    .assertThrows<Feil> { vilkårperiodeGrunnlagService.oppdaterGrunnlag(behandling.id) }
            assertThat(feil.message)
                .isEqualTo("Kan ikke oppdatere grunnlag når behandlingen er låst")
        }
    }
}
