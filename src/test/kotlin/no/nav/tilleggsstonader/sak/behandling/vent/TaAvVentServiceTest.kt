package no.nav.tilleggsstonader.sak.behandling.vent

import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandling.barn.BarnService
import no.nav.tilleggsstonader.sak.behandling.barn.BehandlingBarn
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.fakta.BehandlingFaktaPassAvBarnDto
import no.nav.tilleggsstonader.sak.behandling.fakta.BehandlingFaktaService
import no.nav.tilleggsstonader.sak.behandling.historikk.BehandlingshistorikkService
import no.nav.tilleggsstonader.sak.behandling.historikk.domain.StegUtfall
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.mocks.OppgaveClientMockConfig.Companion.MAPPE_ID_KLAR
import no.nav.tilleggsstonader.sak.infrastruktur.mocks.PdlClientMockConfig
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OpprettOppgave
import no.nav.tilleggsstonader.sak.util.BrukerContextUtil.testWithBrukerContext
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.fagsak
import no.nav.tilleggsstonader.sak.util.henlagtBehandling
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.dummyVilkårperiodeAktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeTestUtil.dummyVilkårperiodeMålgruppe
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

class TaAvVentServiceTest : CleanDatabaseIntegrationTest() {
    @Autowired
    lateinit var settPåVentService: SettPåVentService

    @Autowired
    lateinit var settPåVentRepository: SettPåVentRepository

    @Autowired
    lateinit var oppgaveService: OppgaveService

    @Autowired
    lateinit var behandlingshistorikkService: BehandlingshistorikkService

    @Autowired
    lateinit var taAvVentService: TaAvVentService

    @Autowired
    lateinit var vilkårperiodeService: VilkårperiodeService

    @Autowired
    lateinit var barnService: BarnService

    @Autowired
    lateinit var behandlingFaktaService: BehandlingFaktaService

    val fagsak = fagsak()
    val behandling = behandling(fagsak = fagsak, kravMottatt = LocalDate.of(2025, 1, 6))
    var oppgaveId: Long? = null

    val dummySaksbehandler = "saksbehandler1"

    @BeforeEach
    fun setUp() {
        testoppsettService.lagreFagsak(fagsak)
        testoppsettService.lagre(behandling)
        oppgaveId =
            oppgaveService.opprettOppgave(
                behandling.id,
                OpprettOppgave(Oppgavetype.BehandleSak, tilordnetNavIdent = dummySaksbehandler),
            )
        testWithBrukerContext(dummySaksbehandler) {
            settPåVentService.settPåVent(
                behandling.id,
                settBehandlingPåVent.copy(
                    oppgaveMetadata = SettBehandlingPåVentOppgaveMetadata.OppdaterOppgave(beholdOppgave = true),
                ),
            )
        }
    }

    val settBehandlingPåVent =
        SettBehandlingPåVent(
            årsaker = listOf(ÅrsakSettPåVent.ANNET),
            frist = LocalDate.now().plusDays(3),
            kommentar = "ny beskrivelse",
        )

    @Test
    fun `skal ta av vent og fortsette behandling - uten dto`() {
        testWithBrukerContext(dummySaksbehandler) {
            taAvVentService.taAvVent(behandling.id, TaAvVentDto(kommentar = null))
        }

        validerTattAvVent(behandling.id)
        validerOppdatertOppgave(oppgaveId!!)
        validerHistorikkInnslag(behandling.id, skalHaMetadata = false)
    }

    @Test
    fun `skal ta av vent og fortsette behandling - uten kommentar`() {
        testWithBrukerContext(dummySaksbehandler) {
            taAvVentService.taAvVent(behandling.id, TaAvVentDto(skalTilordnesRessurs = true, kommentar = null))
        }

        validerTattAvVent(behandling.id)
        validerOppdatertOppgave(oppgaveId!!)
        validerHistorikkInnslag(behandling.id, skalHaMetadata = false)
    }

    @Test
    fun `skal ta av vent og fortsette behandling - med kommentar`() {
        testWithBrukerContext(dummySaksbehandler) {
            taAvVentService.taAvVent(
                behandlingId = behandling.id,
                taAvVentDto = TaAvVentDto(skalTilordnesRessurs = true, kommentar = "årsak av vent"),
            )
        }

        validerTattAvVent(behandling.id, kommentar = "årsak av vent")
        validerOppdatertOppgave(oppgaveId!!)
        validerHistorikkInnslag(behandling.id, skalHaMetadata = true)
    }

    @Test
    fun `skal ta av vent og markere oppgave som ufordelt - uten kommentar`() {
        testWithBrukerContext(dummySaksbehandler) {
            taAvVentService.taAvVent(behandling.id, TaAvVentDto(skalTilordnesRessurs = false, kommentar = null))
        }

        validerTattAvVent(behandling.id)
        validerOppdatertOppgave(oppgaveId!!)
        validerHistorikkInnslag(behandling.id, skalHaMetadata = false)
    }

    @Test
    fun `skal ta av vent og markere oppgave som ufordelt - med kommentar`() {
        testWithBrukerContext(dummySaksbehandler) {
            taAvVentService.taAvVent(
                behandlingId = behandling.id,
                taAvVentDto = TaAvVentDto(skalTilordnesRessurs = false, kommentar = "årsak av vent"),
            )
        }

        validerTattAvVent(behandling.id, kommentar = "årsak av vent")
        validerOppdatertOppgave(oppgaveId!!)
        validerHistorikkInnslag(behandling.id, skalHaMetadata = true)
    }

    @Test
    fun `skal feile hvis man ikke er eier av oppgaven`() {
        testWithBrukerContext {
            assertThatThrownBy {
                taAvVentService.taAvVent(
                    behandlingId = behandling.id,
                    taAvVentDto = TaAvVentDto(skalTilordnesRessurs = false, kommentar = "årsak av vent"),
                )
            }.hasMessageContaining("Kan ikke ta behandling av vent når man ikke er eier av oppgaven.")
        }
    }

    @Test
    fun `skal feile hvis behandlingen tas av vent to ganger etter hverandre`() {
        testWithBrukerContext(dummySaksbehandler) {
            taAvVentService.taAvVent(behandling.id, TaAvVentDto())
            assertThatThrownBy {
                taAvVentService.taAvVent(behandling.id, TaAvVentDto())
            }.hasMessageContaining("Behandlingen er ikke på vent")
        }
    }

    @Test
    fun `skal feile hvis det finnes en annen aktiv behandling på fagsaken`() {
        testWithBrukerContext(dummySaksbehandler) {
            testoppsettService.lagre(behandling(fagsak = fagsak))
            assertThatThrownBy {
                taAvVentService.taAvVent(behandling.id, TaAvVentDto())
            }.hasMessageContaining("Det finnes allerede en aktiv behandling på denne fagsaken")
        }
    }

    @Test
    fun `skal nullstille ved endret iverksettingsreferanse selv om vedtaket ble fattet før ventetidspunktet`() {
        testWithBrukerContext(dummySaksbehandler) {
            // Lagre informasjon på behandlingen som skal nullstilles
            taAvVentService.taAvVent(behandling.id, TaAvVentDto())
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeMålgruppe(behandlingId = behandling.id))
            settPåVentService.settPåVent(
                behandling.id,
                settBehandlingPåVent.copy(
                    oppgaveMetadata = SettBehandlingPåVentOppgaveMetadata.OppdaterOppgave(beholdOppgave = true),
                ),
            )

            // Lag ny behandling som "sniker i køen" og blir iverksatt
            val behandlingSomSniker =
                behandling(
                    fagsak = fagsak,
                    status = BehandlingStatus.UTREDES,
                    resultat = BehandlingResultat.INNVILGET,
                    vedtakstidspunkt = LocalDateTime.now().minusDays(1),
                )
            testoppsettService.lagre(behandlingSomSniker)
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeAktivitet(behandlingId = behandlingSomSniker.id))
            testoppsettService.oppdater(behandlingSomSniker.copy(status = BehandlingStatus.IVERKSETTER_VEDTAK))

            assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat)
                .isEqualTo(KanTaAvVentStatus.ANNEN_AKTIV_BEHANDLING_PÅ_FAGSAKEN)
            assertThatThrownBy {
                taAvVentService.taAvVent(behandling.id, TaAvVentDto())
            }.hasMessageContaining("Det finnes allerede en aktiv behandling på denne fagsaken")

            testoppsettService.oppdater(behandlingSomSniker.copy(status = BehandlingStatus.FERDIGSTILT))

            assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat)
                .isEqualTo(KanTaAvVentStatus.MÅ_NULLSTILLE_BEHANDLING)

            // Ta den første behandlingen av vent og sjekk at den blir nullstilt og får ny forrigeIverksatteBehandlingId
            taAvVentService.taAvVent(behandling.id, TaAvVentDto())

            val nullstilteVilkår = vilkårperiodeService.hentVilkårperioder(behandling.id)
            val nullstiltBehandling = testoppsettService.hentBehandling(behandling.id)
            assertThat(nullstiltBehandling.forrigeIverksatteBehandlingId).isEqualTo(behandlingSomSniker.id)
            assertThat(nullstilteVilkår.målgrupper).isEmpty()
            assertThat(nullstilteVilkår.aktiviteter).isNotEmpty()
        }
    }

    @Test
    fun `skal gjøre om førstegangsbehandling til revurdering etter avslag uten å nullstille`() {
        testWithBrukerContext(dummySaksbehandler) {
            taAvVentService.taAvVent(behandling.id, TaAvVentDto())
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeMålgruppe(behandlingId = behandling.id))
            testoppsettService.oppdater(testoppsettService.hentBehandling(behandling.id).copy(steg = StegType.VILKÅR))
            settPåVentService.settPåVent(
                behandling.id,
                settBehandlingPåVent.copy(
                    oppgaveMetadata = SettBehandlingPåVentOppgaveMetadata.OppdaterOppgave(beholdOppgave = true),
                ),
            )

            val avslåttBehandling =
                behandling(
                    fagsak = fagsak,
                    status = BehandlingStatus.UTREDES,
                    resultat = BehandlingResultat.AVSLÅTT,
                    vedtakstidspunkt = LocalDateTime.now().minusDays(1),
                )
            testoppsettService.lagre(avslåttBehandling)
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeAktivitet(behandlingId = avslåttBehandling.id))
            testoppsettService.oppdater(avslåttBehandling.copy(status = BehandlingStatus.FERDIGSTILT))

            val vilkårFør = vilkårperiodeService.hentVilkårperioder(behandling.id)
            assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat).isEqualTo(KanTaAvVentStatus.OK)
            assertThat(testoppsettService.hentBehandling(behandling.id).type).isEqualTo(BehandlingType.FØRSTEGANGSBEHANDLING)

            taAvVentService.taAvVent(behandling.id, TaAvVentDto())

            val oppdatertBehandling = testoppsettService.hentBehandling(behandling.id)
            assertThat(oppdatertBehandling.type).isEqualTo(BehandlingType.REVURDERING)
            assertThat(oppdatertBehandling.forrigeIverksatteBehandlingId).isNull()
            assertThat(oppdatertBehandling.steg).isEqualTo(StegType.VILKÅR)
            assertThat(vilkårperiodeService.hentVilkårperioder(behandling.id)).isEqualTo(vilkårFør)
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `skal beholde revurderingens arbeidsdata etter nytt avslag når iverksettingsreferansen er uendret`(
        harIverksattBehandling: Boolean,
    ) {
        testWithBrukerContext(dummySaksbehandler) {
            val iverksattBehandling =
                if (harIverksattBehandling) {
                    testoppsettService.lagre(
                        behandling(
                            fagsak = fagsak,
                            status = BehandlingStatus.FERDIGSTILT,
                            resultat = BehandlingResultat.INNVILGET,
                            vedtakstidspunkt = LocalDateTime.now().minusDays(2),
                        ),
                    )
                } else {
                    null
                }
            testoppsettService.oppdater(
                testoppsettService.hentBehandling(behandling.id).copy(
                    type = BehandlingType.REVURDERING,
                    forrigeIverksatteBehandlingId = iverksattBehandling?.id,
                ),
            )
            taAvVentService.taAvVent(behandling.id, TaAvVentDto())
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeMålgruppe(behandlingId = behandling.id))
            testoppsettService.oppdater(testoppsettService.hentBehandling(behandling.id).copy(steg = StegType.VILKÅR))
            settPåVentService.settPåVent(
                behandling.id,
                settBehandlingPåVent.copy(
                    oppgaveMetadata = SettBehandlingPåVentOppgaveMetadata.OppdaterOppgave(beholdOppgave = true),
                ),
            )

            testoppsettService.lagre(
                behandling(
                    fagsak = fagsak,
                    type = BehandlingType.REVURDERING,
                    status = BehandlingStatus.FERDIGSTILT,
                    resultat = BehandlingResultat.AVSLÅTT,
                    forrigeIverksatteBehandlingId = iverksattBehandling?.id,
                    vedtakstidspunkt = LocalDateTime.now().plusDays(1),
                ),
            )

            val vilkårFør = vilkårperiodeService.hentVilkårperioder(behandling.id)
            assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat).isEqualTo(KanTaAvVentStatus.OK)

            taAvVentService.taAvVent(behandling.id, TaAvVentDto())

            val oppdatertBehandling = testoppsettService.hentBehandling(behandling.id)
            assertThat(oppdatertBehandling.type).isEqualTo(BehandlingType.REVURDERING)
            assertThat(oppdatertBehandling.forrigeIverksatteBehandlingId).isEqualTo(iverksattBehandling?.id)
            assertThat(oppdatertBehandling.steg).isEqualTo(StegType.VILKÅR)
            assertThat(vilkårperiodeService.hentVilkårperioder(behandling.id)).isEqualTo(vilkårFør)
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `skal automatisk ta av vent uten bruker og beholde oppgaveeier`(tildelt: Boolean) {
        val aktivSettPåVent = settPåVentRepository.findByBehandlingIdAndAktivIsTrue(behandling.id)!!
        settPåVentRepository.update(aktivSettPåVent.copy(årsaker = listOf(ÅrsakSettPåVent.ANNEN_BEHANDLING)))
        val oppgave = mockClients.oppgavelager.hentOppgave(oppgaveId!!)
        val eier = if (tildelt) dummySaksbehandler else null
        mockClients.oppgavelager.oppdaterOppgave(oppgave.copy(tilordnetRessurs = eier))
        taAvVentService.taNesteBehandlingPåFagsakSomVenterPåAnnenBehandlingAvVent(fagsakId = behandling.fagsakId)

        assertThat(testoppsettService.hentBehandling(behandling.id).status).isEqualTo(BehandlingStatus.OPPRETTET)
        assertThat(settPåVentRepository.findByBehandlingIdAndAktivIsTrue(behandling.id)).isNull()
        val oppdatertOppgave = mockClients.oppgavelager.hentOppgave(oppgaveId!!)
        assertThat(oppdatertOppgave.tilordnetRessurs).isEqualTo(eier)
        assertThat(oppdatertOppgave.mappeId).contains(MAPPE_ID_KLAR)
        verify(exactly = 1) { mockClients.oppgaveClient.taAvVentSystem(match { it.oppgaveId == oppgaveId }) }
        verify(exactly = 0) { mockClients.oppgaveClient.taAvVent(any()) }

        taAvVentService.taNesteBehandlingPåFagsakSomVenterPåAnnenBehandlingAvVent(fagsakId = behandling.fagsakId)

        verify(exactly = 1) { mockClients.oppgaveClient.taAvVentSystem(any()) }
    }

    @Test
    fun `skal beholde førstegangsbehandling når en annen førstegangsbehandling er henlagt`() {
        testoppsettService.lagre(henlagtBehandling(fagsak = fagsak))

        testWithBrukerContext(dummySaksbehandler) {
            assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat).isEqualTo(KanTaAvVentStatus.OK)
            taAvVentService.taAvVent(behandling.id, TaAvVentDto())
        }

        assertThat(testoppsettService.hentBehandling(behandling.id).type).isEqualTo(BehandlingType.FØRSTEGANGSBEHANDLING)
    }

    @Test
    fun `oppdaterer sisteIverksatteBehandling om det finnes flere iverksatte behandlinger og behandlinger på vent`() {
        testWithBrukerContext(dummySaksbehandler) {
            // oppretter en eksisterende iverksatt behandling, behandling har denne som forrigeIverksatte
            val førsteIverksatteBehandling =
                behandling(
                    fagsak = fagsak,
                    status = BehandlingStatus.UTREDES,
                    resultat = BehandlingResultat.INNVILGET,
                    vedtakstidspunkt = LocalDateTime.now().minusDays(2),
                    forrigeIverksatteBehandlingId = null,
                )
            testoppsettService.lagre(førsteIverksatteBehandling)
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeAktivitet(behandlingId = førsteIverksatteBehandling.id))
            testoppsettService.ferdigstillBehandling(førsteIverksatteBehandling)

            val behandlingPåVent =
                testoppsettService
                    .hentBehandling(
                        behandling.id,
                    ).copy(forrigeIverksatteBehandlingId = førsteIverksatteBehandling.id)
            testoppsettService.oppdater(behandlingPåVent)

            // Iverksetter ny behandling mens første på vent
            val andreIverksatteBehandling =
                behandling(
                    fagsak = fagsak,
                    status = BehandlingStatus.UTREDES,
                    resultat = BehandlingResultat.INNVILGET,
                    vedtakstidspunkt = LocalDateTime.now().minusDays(1),
                    forrigeIverksatteBehandlingId = førsteIverksatteBehandling.id,
                )
            testoppsettService.lagre(andreIverksatteBehandling)
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeAktivitet(behandlingId = andreIverksatteBehandling.id))
            vilkårperiodeService.opprettVilkårperiode(dummyVilkårperiodeAktivitet(behandlingId = andreIverksatteBehandling.id))
            testoppsettService.ferdigstillBehandling(andreIverksatteBehandling)

            // Ta av behandlingen på vent og sjekk at den blir nullstilt og får ny forrigeIverksatteBehandlingId
            taAvVentService.taAvVent(behandlingPåVent.id, TaAvVentDto())

            val nullstilteVilkår = vilkårperiodeService.hentVilkårperioder(behandling.id)
            val nullstiltBehandling = testoppsettService.hentBehandling(behandling.id)
            assertThat(nullstiltBehandling.forrigeIverksatteBehandlingId).isEqualTo(andreIverksatteBehandling.id)
            assertThat(nullstilteVilkår.målgrupper).isEmpty()
            assertThat(nullstilteVilkår.aktiviteter).hasSize(2)
        }
    }

    /**
     * Utility method for creating a dummy test barn (child)
     */
    private fun dummyBarn(
        behandlingId: BehandlingId,
        ident: String,
    ) = BehandlingBarn(
        behandlingId = behandlingId,
        ident = ident,
    )

    @Test
    fun `skal legge til barn fra forrige behandling som ikke finnes i behandling som tas av vent`() {
        testWithBrukerContext(dummySaksbehandler) {
            // Lag ny behandling med ett barn som blir iverksatt, og legg til en kid på den
            val behandlingSomBlirIverksatt =
                behandling(
                    fagsak = fagsak,
                    status = BehandlingStatus.UTREDES,
                    resultat = BehandlingResultat.INNVILGET,
                    vedtakstidspunkt = LocalDateTime.now().plusDays(1),
                )
            testoppsettService.lagre(behandlingSomBlirIverksatt)

            val barnPåIverksattBehandling = dummyBarn(behandlingSomBlirIverksatt.id, PdlClientMockConfig.BARN_FNR)
            barnService.opprettBarn(listOf(barnPåIverksattBehandling))

            // Legg til et annet barn på behandlingen som tas av vent
            val barnPåBehandlingSomTasAvVent = dummyBarn(behandling.id, PdlClientMockConfig.BARN2_FNR)
            barnService.opprettBarn(listOf(barnPåBehandlingSomTasAvVent))

            // Iverksett behandlingen med barn1
            testoppsettService.ferdigstillBehandling(behandlingSomBlirIverksatt)

            // Vi forventer at barn1 (fra forrige behandling) nå skal bli lagt til behandlingen som tas av vent
            // siden barn1 ikke finnes i behandling som tas av vent fra før
            taAvVentService.taAvVent(behandling.id, TaAvVentDto())

            // Verifiser at begge barna nå er på behandlingen som ble tatt av vent
            val barnEtterTaAvVent = barnService.finnBarnPåBehandling(behandling.id)
            assertThat(barnEtterTaAvVent).hasSize(2)
            assertThat(barnEtterTaAvVent.map { it.ident }).containsExactlyInAnyOrder(
                PdlClientMockConfig.BARN_FNR,
                PdlClientMockConfig.BARN2_FNR,
            )

            // Sjekk at fakta har blitt kopiert rett for barn
            val fakta = behandlingFaktaService.hentFakta(behandling.id) as BehandlingFaktaPassAvBarnDto
            assertThat(fakta.barn.size).isEqualTo(2)
        }
    }

    private fun validerTattAvVent(
        behandlingId: BehandlingId,
        kommentar: String? = null,
    ) {
        with(settPåVentRepository.findAll().single()) {
            assertThat(aktiv).isFalse()
            assertThat(taAvVentKommentar).isEqualTo(kommentar)
        }

        assertThat(testoppsettService.hentBehandling(behandlingId).status)
            .isEqualTo(BehandlingStatus.UTREDES)
    }

    private fun validerOppdatertOppgave(oppgaveId: Long) {
        with(oppgaveService.hentOppgave(oppgaveId)) {
            assertThat(tilordnetRessurs).isEqualTo(tilordnetRessurs)
            assertThat(beskrivelse).contains("Tatt av vent")
            val kravMottatt = behandling.kravMottatt!!
            // between pga at fristen settes basert på klokkesless i [fristBasertPåKlokkeslett]
            assertThat(fristFerdigstillelse).isBetween(kravMottatt.plusDays(1), kravMottatt.plusDays(2))
            assertThat(mappeId).isEqualTo(Optional.of(MAPPE_ID_KLAR))
        }
    }

    private fun validerHistorikkInnslag(
        behandlingId: BehandlingId,
        skalHaMetadata: Boolean,
    ) {
        with(behandlingshistorikkService.finnSisteBehandlingshistorikk(behandlingId)) {
            assertThat(utfall).isEqualTo(StegUtfall.TATT_AV_VENT)
            if (skalHaMetadata) {
                assertThat(metadata).isNotNull()
            } else {
                assertThat(metadata).isNull()
            }
        }
    }
}
