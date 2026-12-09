package no.nav.tilleggsstonader.sak.behandling.vent

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.NullstillBehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.HenlagtÅrsak
import no.nav.tilleggsstonader.sak.behandling.historikk.BehandlingshistorikkService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegService
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.fagsak.domain.Fagsak
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Sporbar
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveDomain
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.util.fagsak
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.time.LocalDateTime
import no.nav.tilleggsstonader.sak.util.behandling as testbehandling

class TaAvVentKjørelisteTest {
    private val behandlingService = mockk<BehandlingService>()
    private val nullstillBehandlingService = mockk<NullstillBehandlingService>(relaxed = true)
    private val behandlingshistorikkService = mockk<BehandlingshistorikkService>(relaxed = true)
    private val settPåVentRepository = mockk<SettPåVentRepository>(relaxed = true)
    private val oppgaveService = mockk<OppgaveService>(relaxed = true)
    private val fagsakService = mockk<FagsakService>(relaxed = true)
    private val stegService = mockk<StegService>(relaxed = true)

    private val taAvVentService =
        TaAvVentService(
            behandlingService = behandlingService,
            nullstillBehandlingService = nullstillBehandlingService,
            behandlingshistorikkService = behandlingshistorikkService,
            settPåVentRepository = settPåVentRepository,
            oppgaveService = oppgaveService,
            fagsakService = fagsakService,
            stegService = stegService,
            settPåVentService = mockk(relaxed = true),
            advisoryLockService = mockk(relaxed = true),
        )

    @ParameterizedTest
    @MethodSource("dagligReiseOgVedtakstrinn")
    fun `henlagt kjøreliste krever ny vedtakslagring for daglig reise i vedtakstrinn`(
        stønadstype: Stønadstype,
        steg: StegType,
    ) {
        val fagsak = fagsak(stønadstype = stønadstype)
        val behandling = revurderingPåVent(fagsak, steg)
        val ventetidspunkt = (14 januar 2026).atTime(10, 0)
        val henlagtKjøreliste = henlagtKjøreliste(fagsak, ventetidspunkt.plusSeconds(1))
        stubbBehandling(behandling, fagsak, listOf(henlagtKjøreliste), ventetidspunkt)

        assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat)
            .isEqualTo(KanTaAvVentStatus.OK)
        taAvVentService.taAvVent(behandling.id, TaAvVentDto())

        verify(exactly = 1) { stegService.resetSteg(behandling.id, StegType.BEREGNE_YTELSE) }
    }

    @ParameterizedTest
    @MethodSource("utenforRegel")
    fun `henlagt kjøreliste krever ikke ny vedtakslagring utenfor regelens stønadstype behandlingstype eller steg`(
        stønadstype: Stønadstype,
        behandlingstype: BehandlingType,
        steg: StegType,
    ) {
        val fagsak = fagsak(stønadstype = stønadstype)
        val behandling = revurderingPåVent(fagsak, steg, behandlingstype)
        val ventetidspunkt = (14 januar 2026).atTime(10, 0)
        val henlagtKjøreliste = henlagtKjøreliste(fagsak, ventetidspunkt.plusSeconds(1))
        stubbBehandling(behandling, fagsak, listOf(henlagtKjøreliste), ventetidspunkt)

        assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat).isEqualTo(KanTaAvVentStatus.OK)
        taAvVentService.taAvVent(behandling.id, TaAvVentDto())

        verify(exactly = 0) { stegService.resetSteg(any(), any()) }
    }

    @ParameterizedTest
    @MethodSource("henleggelsestidspunkter")
    fun `henleggelse må være nyere enn aktiv venteregistrering`(sekunderEtterVent: Long) {
        val fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO)
        val behandling = revurderingPåVent(fagsak, StegType.KJØRELISTE)
        val ventetidspunkt = (14 januar 2026).atTime(10, 0)
        val henlagtKjøreliste = henlagtKjøreliste(fagsak, ventetidspunkt.plusSeconds(sekunderEtterVent))
        stubbBehandling(behandling, fagsak, listOf(henlagtKjøreliste), ventetidspunkt)

        assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat).isEqualTo(KanTaAvVentStatus.OK)
        taAvVentService.taAvVent(behandling.id, TaAvVentDto())

        verify(exactly = if (sekunderEtterVent > 0) 1 else 0) {
            stegService.resetSteg(behandling.id, StegType.BEREGNE_YTELSE)
        }
    }

    @Test
    fun `faktisk nytt vedtak har forrang foran henlagt kjøreliste`() {
        val fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO)
        val behandling = revurderingPåVent(fagsak, StegType.KJØRELISTE)
        val ventetidspunkt = (14 januar 2026).atTime(10, 0)
        val nyttVedtak = testbehandling(fagsak, status = BehandlingStatus.FERDIGSTILT, resultat = BehandlingResultat.INNVILGET)
        stubbBehandling(
            behandling = behandling,
            fagsak = fagsak,
            andreBehandlinger = listOf(henlagtKjøreliste(fagsak, ventetidspunkt.plusSeconds(1)), nyttVedtak),
            ventetidspunkt = ventetidspunkt,
        )
        every { behandlingService.finnSisteIverksatteBehandling(fagsak.id) } returns
            nyttVedtak.copy(vedtakstidspunkt = ventetidspunkt.plusSeconds(2))

        assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat)
            .isEqualTo(KanTaAvVentStatus.MÅ_NULLSTILLE_BEHANDLING)
    }

    @Test
    fun `annen aktiv behandling blokkerer ta av vent`() {
        val fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO)
        val behandling = revurderingPåVent(fagsak, StegType.KJØRELISTE)
        val aktivBehandling = testbehandling(fagsak, status = BehandlingStatus.UTREDES)
        stubbBehandling(behandling, fagsak, listOf(aktivBehandling))

        assertThat(taAvVentService.kanTaAvVent(behandling.id).resultat)
            .isEqualTo(KanTaAvVentStatus.ANNEN_AKTIV_BEHANDLING_PÅ_FAGSAKEN)
    }

    @Test
    fun `ta av vent sender behandling tilbake til vedtakslagring uten full nullstilling`() {
        val fagsak = fagsak(stønadstype = Stønadstype.DAGLIG_REISE_TSO)
        val behandling = revurderingPåVent(fagsak, StegType.SEND_TIL_BESLUTTER)
        val ventetidspunkt = (14 januar 2026).atTime(10, 0)
        stubbBehandling(behandling, fagsak, listOf(henlagtKjøreliste(fagsak, ventetidspunkt.plusSeconds(1))), ventetidspunkt)
        taAvVentService.taAvVent(
            behandling.id,
            TaAvVentDto(settBehandlingStatusTil = BehandlingStatus.FATTER_VEDTAK),
        )

        verify { behandlingService.oppdaterStatusPåBehandling(behandling.id, BehandlingStatus.UTREDES) }
        verify { stegService.resetSteg(behandling.id, StegType.BEREGNE_YTELSE) }
        verify(exactly = 0) { nullstillBehandlingService.nullstillBehandling(any()) }
    }

    private fun revurderingPåVent(
        fagsak: Fagsak,
        steg: StegType,
        type: BehandlingType = BehandlingType.REVURDERING,
    ) = testbehandling(
        fagsak = fagsak,
        status = BehandlingStatus.SATT_PÅ_VENT,
        steg = steg,
        type = type,
        forrigeIverksatteBehandlingId = BehandlingId.random(),
    )

    private fun henlagtKjøreliste(
        fagsak: Fagsak,
        vedtakstidspunkt: LocalDateTime,
    ) = testbehandling(
        fagsak = fagsak,
        status = BehandlingStatus.FERDIGSTILT,
        type = BehandlingType.KJØRELISTE,
        resultat = BehandlingResultat.HENLAGT,
        henlagtÅrsak = HenlagtÅrsak.ANNET,
        vedtakstidspunkt = vedtakstidspunkt,
    )

    private fun stubbBehandling(
        behandling: Behandling,
        fagsak: Fagsak,
        andreBehandlinger: List<Behandling> = emptyList(),
        ventetidspunkt: LocalDateTime = (14 januar 2026).atTime(10, 0),
    ) {
        every { behandlingService.hentBehandling(behandling.id) } returns behandling
        every { behandlingService.hentBehandlinger(behandling.fagsakId) } returns listOf(behandling) + andreBehandlinger
        every { behandlingService.finnSisteIverksatteBehandling(fagsak.id) } returns
            testbehandling(id = behandling.forrigeIverksatteBehandlingId!!)
        every { behandlingService.oppdaterStatusPåBehandling(behandling.id, BehandlingStatus.UTREDES) } returns
            behandling.copy(status = BehandlingStatus.UTREDES)
        every { settPåVentRepository.update(any()) } answers { firstArg<SettPåVent>() }
        every { oppgaveService.hentBehandleSakOppgaveDomainSomIkkeErFerdigstilt(behandling.id) } returns
            mockk<OppgaveDomain>(relaxed = true) {
                every { gsakOppgaveId } returns 1L
            }
        every { fagsakService.hentFagsak(fagsak.id) } returns fagsak
        every { settPåVentRepository.findByBehandlingIdAndAktivIsTrue(behandling.id) } returns
            SettPåVent(
                behandlingId = behandling.id,
                årsaker = listOf(ÅrsakSettPåVent.BEHANDLE_KJØRELISTE_PÅ_VENT),
                kommentar = null,
                sporbar = Sporbar(opprettetTid = ventetidspunkt),
            )
    }

    companion object {
        @JvmStatic
        fun dagligReiseOgVedtakstrinn(): List<Arguments> =
            listOf(Stønadstype.DAGLIG_REISE_TSO, Stønadstype.DAGLIG_REISE_TSR).flatMap { stønadstype ->
                listOf(StegType.KJØRELISTE, StegType.BEREGNING, StegType.SIMULERING, StegType.SEND_TIL_BESLUTTER)
                    .map { steg -> Arguments.of(stønadstype, steg) }
            }

        @JvmStatic
        fun utenforRegel(): List<Arguments> =
            listOf(
                Arguments.of(Stønadstype.BARNETILSYN, BehandlingType.REVURDERING, StegType.KJØRELISTE),
                Arguments.of(Stønadstype.DAGLIG_REISE_TSO, BehandlingType.KJØRELISTE, StegType.KJØRELISTE),
                Arguments.of(Stønadstype.DAGLIG_REISE_TSO, BehandlingType.REVURDERING, StegType.INNGANGSVILKÅR),
            )

        @JvmStatic
        fun henleggelsestidspunkter(): List<Long> = listOf(-1L, 0L, 1L)
    }
}
