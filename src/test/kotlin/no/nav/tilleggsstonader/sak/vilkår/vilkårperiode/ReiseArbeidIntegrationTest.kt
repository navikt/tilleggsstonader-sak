package no.nav.tilleggsstonader.sak.vilkår.vilkårperiode

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.test.fnr.FnrGenerator
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.IntegrationTest
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.opprettelse.dummy.TestBehandlingRequest
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegController
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.fagsak.domain.PersonIdent
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.mockIsEnabled
import no.nav.tilleggsstonader.sak.integrasjonstest.Testklient
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectOkWithBody
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.opprettOgTilordneOppgaveForBehandling
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.tasks.kjørTasksKlareForProsessering
import no.nav.tilleggsstonader.sak.opplysninger.søknad.SøknadService
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseArbeidUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.MålgruppeType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.FaktaOgSvarMålgruppeDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.LagreVilkårperiode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate

class ReiseArbeidIntegrationTest : IntegrationTest() {
    @Autowired
    private lateinit var søknadService: SøknadService

    @Autowired
    private lateinit var vilkårRepository: VilkårRepository

    @Test
    fun `reise for å komme i arbeid kan opprettes uten søknad og ferdigstille inngangsvilkår uten aktivitet`() {
        unleashService.mockIsEnabled(Toggle.KAN_BEHANDLE_REISE_ARBEID, value = true)
        val klient = Testklient(this)
        val arenaVedtakTom = LocalDate.now().minusDays(10)
        val request = TestBehandlingRequest(FnrGenerator.generer(1 januar 2000), Stønadstype.REISE_ARBEID)
        val behandlingId = klient.post("/api/test/opprett-behandling", request).expectOkWithBody<BehandlingId>()
        val behandling = kall.behandling.hent(behandlingId)
        assertThat(behandling.type).isEqualTo(BehandlingType.FØRSTEGANGSBEHANDLING)
        assertThat(søknadService.hentSøknadMetadata(behandlingId)).isNull()
        klient
            .get("/api/behandling/$behandlingId/fakta")
            .expectStatus()
            .isOk
            .expectBody()
            .json(
                """
                {
                    "@type": "REISE_ARBEID",
                    "søknadMottattTidspunkt": null,
                    "hovedytelse": null,
                    "dokumentasjon": null,
                    "arena": { "vedtakTom": "$arenaVedtakTom" }
                }
                """.trimIndent(),
            )

        val arbeidssøker =
            LagreVilkårperiode(
                behandlingId = behandlingId,
                type = MålgruppeType.ARBEIDSSØKER,
                fom = 1 januar 2026,
                tom = 12 januar 2026,
                begrunnelse = "Registrert arbeidssøker i perioden",
                faktaOgSvar = FaktaOgSvarMålgruppeDto(),
            )
        kall.vilkårperiode.apiRespons
            .opprett(arbeidssøker)
            .expectStatus()
            .isForbidden

        kjørTasksKlareForProsessering()
        unleashService.mockIsEnabled(Toggle.KAN_BEHANDLE_REISE_ARBEID, value = false)
        kall.vilkårperiode.apiRespons
            .opprett(arbeidssøker)
            .expectStatus()
            .isBadRequest
        unleashService.mockIsEnabled(Toggle.KAN_BEHANDLE_REISE_ARBEID, value = true)

        kall.vilkårperiode.opprett(arbeidssøker)
        kall.vilkårperiode.opprett(
            arbeidssøker.copy(type = MålgruppeType.INGEN_MÅLGRUPPE, fom = 13 januar 2026, tom = 20 januar 2026),
        )

        val perioder = kall.vilkårperiode.hentForBehandling(behandlingId).vilkårperioder
        assertThat(perioder.målgrupper.map { it.type })
            .containsExactlyInAnyOrder(MålgruppeType.ARBEIDSSØKER, MålgruppeType.INGEN_MÅLGRUPPE)
        assertThat(perioder.målgrupper.single { it.type == MålgruppeType.ARBEIDSSØKER }.begrunnelse)
            .isEqualTo(arbeidssøker.begrunnelse)
        kall.vilkårperiode.apiRespons
            .opprett(arbeidssøker.copy(type = AktivitetType.UTDANNING))
            .expectStatus()
            .isBadRequest
        kall.steg.ferdigstill(
            behandlingId = behandlingId,
            dto = StegController.FerdigstillStegRequest(steg = StegType.INNGANGSVILKÅR),
        )
        assertThat(kall.behandling.hent(behandlingId).steg).isEqualTo(StegType.VILKÅR)
        kall.steg.ferdigstill(behandlingId = behandlingId, dto = StegController.FerdigstillStegRequest(steg = StegType.VILKÅR))
        assertThat(kall.behandling.hent(behandlingId).steg).isEqualTo(StegType.BEREGNE_YTELSE)
    }

    @Test
    fun `kan ferdigstille vilkårssteget med flere reiser på samme dato`() {
        unleashService.mockIsEnabled(Toggle.KAN_BEHANDLE_REISE_ARBEID, value = true)
        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(
                behandling = behandling(steg = StegType.VILKÅR),
                stønadstype = Stønadstype.REISE_ARBEID,
                identer = setOf(PersonIdent(FnrGenerator.generer())),
            )
        opprettOgTilordneOppgaveForBehandling(behandling.id)
        val reisedato = 5 januar 2026
        repeat(2) {
            vilkårRepository.insert(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.REISE_ARBEID,
                    resultat = Vilkårsresultat.IKKE_OPPFYLT,
                    fom = reisedato,
                    tom = reisedato,
                    fakta = FaktaReiseArbeidUbestemt(adresse = "Reiseveien 1"),
                ),
            )
        }

        kall.steg.ferdigstill(behandlingId = behandling.id, dto = StegController.FerdigstillStegRequest(steg = StegType.VILKÅR))

        assertThat(kall.behandling.hent(behandling.id).steg).isEqualTo(StegType.BEREGNE_YTELSE)
    }
}
