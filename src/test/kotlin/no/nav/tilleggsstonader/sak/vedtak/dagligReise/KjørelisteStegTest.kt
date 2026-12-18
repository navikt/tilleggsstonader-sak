package no.nav.tilleggsstonader.sak.vedtak.dagligReise

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.tilleggsstonader.libs.feil.ApiFeil
import no.nav.tilleggsstonader.libs.test.assertions.catchThrowableOfType
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.tilUkeIÅr
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.oppfølgingskontor.OppfølgingskontorService
import no.nav.tilleggsstonader.sak.privatbil.KjørelisteId
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørelisteService
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørtUke
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.AvklartKjørtUkeStatus
import no.nav.tilleggsstonader.sak.privatbil.avklartedager.UkeStatus
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.util.saksbehandling
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.beregning.privatBil.PrivatBilBeregningService
import no.nav.tilleggsstonader.sak.vedtak.sats.SatsPrivatBilProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow

class KjørelisteStegTest {
    private val privatBilBeregningService = mockk<PrivatBilBeregningService>(relaxed = true)
    private val vedtakService = mockk<VedtakService>(relaxed = true)
    private val oppfølgingskontorService = mockk<OppfølgingskontorService>(relaxed = true)
    private val dagligReiseVedtakService = mockk<DagligReiseVedtakService>(relaxed = true)
    private val avklartKjørelisteService = mockk<AvklartKjørelisteService>()
    private val satsPrivatBilProvider = mockk<SatsPrivatBilProvider>()

    private val steg =
        KjørelisteSteg(
            privatBilBeregningService = privatBilBeregningService,
            vedtakService = vedtakService,
            oppfølgingskontorService = oppfølgingskontorService,
            dagligReiseVedtakService = dagligReiseVedtakService,
            avklartKjørelisteService = avklartKjørelisteService,
            satsPrivatBilProvider = satsPrivatBilProvider,
        )

    private val saksbehandling = saksbehandling(steg = StegType.KJØRELISTE)

    @BeforeEach
    fun setUp() {
        every { avklartKjørelisteService.hentAvklarteUkerForBehandling(saksbehandling.id) } returns emptyList()
    }

    @Test
    fun `skal ikke kaste feil når det ikke finnes avklarte uker`() {
        assertDoesNotThrow {
            steg.validerSteg(saksbehandling)
        }

        verify(exactly = 1) {
            avklartKjørelisteService.hentAvklarteUkerForBehandling(saksbehandling.id)
        }
    }

    @Test
    fun `skal ikke kaste feil når ingen uker har avvik`() {
        every { avklartKjørelisteService.hentAvklarteUkerForBehandling(saksbehandling.id) } returns
            listOf(
                avklartKjørtUke(UkeStatus.OK_AUTOMATISK),
                avklartKjørtUke(UkeStatus.OK_MANUELT),
                avklartKjørtUke(UkeStatus.IKKE_MOTTATT_KJØRELISTE),
            )

        assertDoesNotThrow {
            steg.validerSteg(saksbehandling)
        }

        verify(exactly = 1) {
            avklartKjørelisteService.hentAvklarteUkerForBehandling(saksbehandling.id)
        }
    }

    @Test
    fun `skal kaste feil når det finnes minst én uke med avvik`() {
        every { avklartKjørelisteService.hentAvklarteUkerForBehandling(saksbehandling.id) } returns
            listOf(
                avklartKjørtUke(UkeStatus.OK_MANUELT),
                avklartKjørtUke(UkeStatus.AVVIK),
            )

        val feil =
            catchThrowableOfType<ApiFeil> {
                steg.validerSteg(saksbehandling)
            }

        assertThat(feil.message).isEqualTo("Kan ikke gå videre til neste steg da det finnes uker med avvik")
        verify(exactly = 1) {
            avklartKjørelisteService.hentAvklarteUkerForBehandling(saksbehandling.id)
        }
    }

    private fun avklartKjørtUke(status: UkeStatus): AvklartKjørtUke {
        val fom = 1 januar 2024
        val tom = 7 januar 2024

        return AvklartKjørtUke(
            behandlingId = saksbehandling.id,
            kjørelisteId = KjørelisteId.random(),
            reiseId = dummyReiseId,
            fom = fom,
            tom = tom,
            uke = fom.tilUkeIÅr(),
            status = status,
            avvik = emptySet(),
            avklartKjørtUkeStatus = AvklartKjørtUkeStatus.NY,
            dager = emptySet(),
        )
    }
}
