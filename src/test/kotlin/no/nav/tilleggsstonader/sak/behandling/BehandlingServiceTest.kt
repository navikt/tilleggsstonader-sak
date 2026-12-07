package no.nav.tilleggsstonader.sak.behandling

import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkObject
import io.mockk.verify
import no.nav.familie.prosessering.internal.TaskService
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.sak.behandling.BehandlingUtil.utledBehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingRepository
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingÅrsak
import no.nav.tilleggsstonader.sak.behandling.domain.HenlagtÅrsak
import no.nav.tilleggsstonader.sak.behandling.domain.HenlagtÅrsak.FEILREGISTRERT
import no.nav.tilleggsstonader.sak.behandling.domain.HenlagtÅrsak.TRUKKET_TILBAKE
import no.nav.tilleggsstonader.sak.behandling.dto.HenlagtDto
import no.nav.tilleggsstonader.sak.behandling.historikk.BehandlingshistorikkService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FagsakId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Endret
import no.nav.tilleggsstonader.sak.infrastruktur.database.Sporbar
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.SikkerhetContext
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.mockUnleashService
import no.nav.tilleggsstonader.sak.behandling.vent.TaAvVentService
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørelisteService
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.henlagtBehandling
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import java.time.LocalDateTime
import java.util.Optional

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class BehandlingServiceTest {
    private val behandlingRepository: BehandlingRepository = mockk()
    private val behandlingshistorikkService: BehandlingshistorikkService = mockk(relaxed = true)
    private val taskService: TaskService = mockk(relaxed = true)
    private val avklartKjørelisteService: AvklartKjørelisteService = mockk(relaxed = true)
    private val taAvVentService: TaAvVentService = mockk(relaxed = true)

    private val behandlingService =
        BehandlingService(
            behandlingsjournalpostRepository = mockk(),
            behandlingRepository = behandlingRepository,
            eksternBehandlingIdRepository = mockk(),
            behandlingshistorikkService = behandlingshistorikkService,
            taskService = taskService,
            unleashService = mockUnleashService(),
            taAvVentService = taAvVentService,
        )

    private val behandlingSlot = slot<Behandling>()

    @BeforeAll
    fun setUp() {
        mockkObject(SikkerhetContext)
        every {
            behandlingRepository.update(capture(behandlingSlot))
        } answers {
            behandlingSlot.captured
        }
        every { SikkerhetContext.hentSaksbehandler() } returns "bob"
    }

    @AfterAll
    fun tearDown() {
        unmockkObject(SikkerhetContext)
    }

    @BeforeEach
    fun reset() {
        clearAllMocks(answers = false)
    }

    @Test
    fun `skal ta av vent kun når status endres til ferdigstilt`() {
        val fagsak = fagsak()
        val behandling = behandling(fagsak = fagsak, status = BehandlingStatus.IVERKSETTER_VEDTAK)
        every { behandlingRepository.findById(behandling.id) } returns Optional.of(behandling)

        behandlingService.oppdaterStatusPåBehandling(behandling.id, BehandlingStatus.FERDIGSTILT)

        verify(exactly = 1) {
            taAvVentService.taAvVentEldsteBehandlingSomVenterPåAnnenBehandling(fagsak.id)
        }

        clearAllMocks(answers = false)
        every { behandlingRepository.findById(behandling.id) } returns Optional.of(behandling)

        behandlingService.oppdaterStatusPåBehandling(behandling.id, BehandlingStatus.IVERKSETTER_VEDTAK)

        verify(exactly = 0) {
            taAvVentService.taAvVentEldsteBehandlingSomVenterPåAnnenBehandling(any())
        }
    }

    @Nested
    inner class HenleggBehandling {
        @Test
        internal fun `skal kunne henlegge behandling som er førstegangsbehandling`() {
            val behandling =
                behandling(fagsak(), type = BehandlingType.FØRSTEGANGSBEHANDLING, status = BehandlingStatus.UTREDES)
            henleggOgForventOk(behandling)
        }

        @Test
        internal fun `skal kunne henlegge behandling som er revurdering`() {
            val behandling = behandling(fagsak(), type = BehandlingType.REVURDERING, status = BehandlingStatus.UTREDES)
            henleggOgForventOk(behandling)
        }

        private fun henleggOgForventOk(behandling: Behandling) {
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling

            behandlingService.henleggBehandling(behandling.id, HenlagtDto(FEILREGISTRERT))
            assertThat(behandlingSlot.captured.status).isEqualTo(BehandlingStatus.FERDIGSTILT)
            assertThat(behandlingSlot.captured.resultat).isEqualTo(BehandlingResultat.HENLAGT)
            assertThat(behandlingSlot.captured.steg).isEqualTo(StegType.BEHANDLING_FERDIGSTILT)
            assertThat(behandlingSlot.captured.vedtakstidspunkt).isNotNull
        }

        @Test
        internal fun `skal ikke kunne henlegge behandling hvor vedtak fattes`() {
            val behandling =
                behandling(
                    fagsak(),
                    type = BehandlingType.FØRSTEGANGSBEHANDLING,
                    status = BehandlingStatus.FATTER_VEDTAK,
                )
            henleggOgForventApiFeilmelding(behandling, FEILREGISTRERT)
        }

        @Test
        internal fun `skal ikke kunne henlegge behandling som er iverksatt`() {
            val behandling =
                behandling(
                    fagsak(),
                    type = BehandlingType.FØRSTEGANGSBEHANDLING,
                    status = BehandlingStatus.IVERKSETTER_VEDTAK,
                )
            henleggOgForventApiFeilmelding(behandling, TRUKKET_TILBAKE)
        }

        @Test
        internal fun `skal ikke kunne henlegge behandling som er ferdigstilt`() {
            val behandling =
                behandling(fagsak(), type = BehandlingType.FØRSTEGANGSBEHANDLING, status = BehandlingStatus.FERDIGSTILT)
            henleggOgForventApiFeilmelding(behandling, TRUKKET_TILBAKE)
        }

        private fun henleggOgForventApiFeilmelding(
            behandling: Behandling,
            henlagtÅrsak: HenlagtÅrsak,
        ) {
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling

            val feil: ApiFeil =
                assertThrows {
                    behandlingService.henleggBehandling(behandling.id, HenlagtDto(henlagtÅrsak))
                }

            assertThat(feil.httpStatus).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        internal fun `skal kunne henlegge behandling med årsak allerede behandlet`() {
            val behandling =
                behandling(fagsak(), type = BehandlingType.FØRSTEGANGSBEHANDLING, status = BehandlingStatus.UTREDES)
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling

            behandlingService.henleggBehandling(behandling.id, HenlagtDto(HenlagtÅrsak.ALLEREDE_BEHANDLET))
            assertThat(behandlingSlot.captured.henlagtÅrsak).isEqualTo(HenlagtÅrsak.ALLEREDE_BEHANDLET)
        }

        @Test
        internal fun `skal kunne henlegge behandling med årsak annet når begrunnelse er fylt ut`() {
            val behandling =
                behandling(fagsak(), type = BehandlingType.FØRSTEGANGSBEHANDLING, status = BehandlingStatus.UTREDES)
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling

            behandlingService.henleggBehandling(
                behandling.id,
                HenlagtDto(HenlagtÅrsak.ANNET, begrunnelse = "En annen begrunnelse"),
            )
            assertThat(behandlingSlot.captured.henlagtÅrsak).isEqualTo(HenlagtÅrsak.ANNET)
        }

        @Test
        internal fun `skal ikke kunne henlegge behandling med årsak annet uten begrunnelse`() {
            val behandling =
                behandling(fagsak(), type = BehandlingType.FØRSTEGANGSBEHANDLING, status = BehandlingStatus.UTREDES)
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling

            val feil: ApiFeil =
                assertThrows {
                    behandlingService.henleggBehandling(behandling.id, HenlagtDto(HenlagtÅrsak.ANNET))
                }

            assertThat(feil.httpStatus).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        internal fun `skal ikke kunne henlegge behandling med årsak annet når begrunnelse kun er blanke tegn`() {
            val behandling =
                behandling(fagsak(), type = BehandlingType.FØRSTEGANGSBEHANDLING, status = BehandlingStatus.UTREDES)
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling

            val feil: ApiFeil =
                assertThrows {
                    behandlingService.henleggBehandling(behandling.id, HenlagtDto(HenlagtÅrsak.ANNET, begrunnelse = "   "))
                }

            assertThat(feil.httpStatus).isEqualTo(HttpStatus.BAD_REQUEST)
        }
    }

    @Nested
    inner class OppdaterResultatPåBehandling {
        private val behandling = behandling()

        @Test
        internal fun `skal sette vedtakstidspunkt når man setter resultat`() {
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling.copy(resultat = BehandlingResultat.IKKE_SATT)
            behandlingService.oppdaterResultatPåBehandling(BehandlingId.random(), BehandlingResultat.INNVILGET)
        }

        @Test
        internal fun `skal feile hvis resultatet på behandlingen allerede er satt`() {
            every {
                behandlingRepository.findByIdOrThrow(any())
            } returns behandling.copy(resultat = BehandlingResultat.INNVILGET)
            assertThatThrownBy {
                behandlingService.oppdaterResultatPåBehandling(BehandlingId.random(), BehandlingResultat.INNVILGET)
            }.hasMessageContaining("Kan ikke endre resultat på behandling når resultat")
        }

        @Test
        internal fun `skal feile hvis man setter IKKE_SATT`() {
            assertThatThrownBy {
                behandlingService.oppdaterResultatPåBehandling(BehandlingId.random(), BehandlingResultat.IKKE_SATT)
            }.hasMessageContaining("Må sette et endelig resultat")
        }
    }

    @Nested
    inner class HentBehandlinger {
        @Test
        internal fun `skal sortere behandlinger etter vedtakstidspunkt og til sist uten vedtakstidspunkt`() {
            val tiDagerSiden = LocalDateTime.now().minusDays(10)
            val femFagerSiden = LocalDateTime.now().minusDays(5)
            val now = LocalDateTime.now()
            val behandling1 = opprettBehandling(femFagerSiden, tiDagerSiden, tiDagerSiden)
            val behandling2 = opprettBehandling(null, femFagerSiden, femFagerSiden)
            val behandling3 = opprettBehandling(tiDagerSiden, now, now)
            every {
                behandlingRepository.findByFagsakId(any())
            } returns listOf(behandling1, behandling2, behandling3)

            val hentBehandlinger = behandlingService.hentBehandlinger(FagsakId.random())
            assertThat(hentBehandlinger)
                .containsExactly(behandling3, behandling1, behandling2)
        }

        private fun opprettBehandling(
            vedtakstidspunkt: LocalDateTime?,
            opprettetTid: LocalDateTime,
            endretTid: LocalDateTime,
        ) = behandling(vedtakstidspunkt = vedtakstidspunkt).copy(
            sporbar =
                Sporbar(
                    opprettetTid = opprettetTid,
                    endret = Endret(endretTid = endretTid),
                ),
        )
    }

    @Nested
    inner class HarÅpenKjørelisteBehandling {
        @Test
        internal fun `skal returnere true når det finnes en åpen kjørelistebehandling`() {
            val fagsakId = FagsakId.random()
            every {
                behandlingRepository.findByFagsakId(fagsakId)
            } returns
                listOf(
                    behandling(fagsak = fagsak(id = fagsakId), type = BehandlingType.KJØRELISTE, status = BehandlingStatus.UTREDES),
                )

            assertThat(behandlingService.harÅpenKjørelisteBehandling(fagsakId)).isTrue()
        }

        @Test
        internal fun `skal returnere false når det ikke finnes en åpen kjørelistebehandling`() {
            val fagsakId = FagsakId.random()
            every {
                behandlingRepository.findByFagsakId(fagsakId)
            } returns
                listOf(
                    behandling(fagsak = fagsak(id = fagsakId), type = BehandlingType.KJØRELISTE, status = BehandlingStatus.FERDIGSTILT),
                )

            assertThat(behandlingService.harÅpenKjørelisteBehandling(fagsakId)).isFalse()
        }
    }

    @Nested
    inner class UtledNesteBehandlingstype {
        @Test
        internal fun `skal returnere revurdering hvis det finnes en ferdigstillt førstegangsbehandling som ikke er henlagt`() {
            val fagsak = fagsak()
            every {
                behandlingRepository.findByFagsakId(fagsak.id)
            } returns
                listOf(
                    behandling(
                        fagsak,
                        type = BehandlingType.FØRSTEGANGSBEHANDLING,
                        resultat = BehandlingResultat.INNVILGET,
                        status = BehandlingStatus.FERDIGSTILT,
                    ),
                )

            assertThat(behandlingService.utledNesteBehandlingstype(fagsak.id)).isEqualTo(BehandlingType.REVURDERING)
        }

        @Test
        internal fun `skal returnere førstegangsbehandling hvis det ikke finnes en førstegangsbehandling`() {
            val fagsak = fagsak()
            every {
                behandlingRepository.findByFagsakId(fagsak.id)
            } returns emptyList()

            assertThat(behandlingService.utledNesteBehandlingstype(fagsak.id)).isEqualTo(BehandlingType.FØRSTEGANGSBEHANDLING)
        }

        @Test
        internal fun `skal returnere førstegangsbehandling hvis det finnes en førstegangsbehandling som er henlagt`() {
            val fagsak = fagsak()
            every {
                behandlingRepository.findByFagsakId(fagsak.id)
            } returns listOf(henlagtBehandling(fagsak))

            assertThat(behandlingService.utledNesteBehandlingstype(fagsak.id)).isEqualTo(BehandlingType.FØRSTEGANGSBEHANDLING)
        }

        @Test
        internal fun `skal returnere førstegangsbehandling hvis det finnes en førstegangsbehandling på vent`() {
            val fagsak = fagsak()
            every {
                behandlingRepository.findByFagsakId(fagsak.id)
            } returns
                listOf(
                    behandling(
                        fagsak,
                        type = BehandlingType.FØRSTEGANGSBEHANDLING,
                        status = BehandlingStatus.SATT_PÅ_VENT,
                        resultat = BehandlingResultat.IKKE_SATT,
                    ),
                )

            assertThat(behandlingService.utledNesteBehandlingstype(fagsak.id)).isEqualTo(BehandlingType.FØRSTEGANGSBEHANDLING)
        }

        @Test
        internal fun `skal returnere kjørelistebehandling dersom årsak er kjøreliste`() {
            val fagsak = fagsak()
            every {
                behandlingRepository.findByFagsakId(fagsak.id)
            } returns
                listOf(
                    behandling(
                        fagsak,
                        type = BehandlingType.FØRSTEGANGSBEHANDLING,
                        status = BehandlingStatus.FERDIGSTILT,
                        resultat = BehandlingResultat.INNVILGET,
                    ),
                )

            assertThat(
                behandlingService.utledNesteBehandlingstype(fagsak.id, behandlingÅrsak = BehandlingÅrsak.KJØRELISTE),
            ).isEqualTo(BehandlingType.KJØRELISTE)
        }
    }
}

fun BehandlingService.utledNesteBehandlingstype(
    fagsakId: FagsakId,
    behandlingÅrsak: BehandlingÅrsak = BehandlingÅrsak.SØKNAD,
): BehandlingType {
    val behandlinger = hentBehandlinger(fagsakId)
    return utledBehandlingType(behandlinger, behandlingÅrsak)
}
