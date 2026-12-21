package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.test.fnr.FnrGenerator
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.IntegrationTest
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.fagsak.domain.PersonIdent
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.mockIsEnabled
import no.nav.tilleggsstonader.sak.integrasjonstest.Testklient
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectOkWithBody
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectProblemDetail
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.opprettOgTilordneOppgaveForBehandling
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseArbeidUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.SvarOgBegrunnelse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidPrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidTaxiDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidUbestemtDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.LagreReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.ReiseArbeidVilkårDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.SlettReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.SlettReiseArbeidVilkårResultat
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import java.math.BigDecimal

class ReiseArbeidVilkårControllerTest : IntegrationTest() {
    @Autowired
    private lateinit var vilkårRepository: VilkårRepository

    private val behandlingId = BehandlingId.random()
    private val klient = Testklient(this)
    private val url get() = "/api/vilkar/reise-arbeid/$behandlingId"
    private val reisedato = 5 januar 2026
    private val utenTransport = FaktaReiseArbeidUbestemtDto(adresse = "Reiseveien 1")
    private val nødvendigUtgift = NødvendigUtgiftDto(erUtgiftenNødvendig = SvarJaNei.JA, begrunnelse = null)
    private val offentligTransport =
        FaktaReiseArbeidOffentligTransportDto(
            adresse = "Reiseveien 2",
            utgifterOffentligTransport = BigDecimal(250),
            nødvendigUtgift = nødvendigUtgift,
        )
    private val bil =
        FaktaReiseArbeidPrivatBilDto(
            adresse = "Reiseveien 3",
            totalReiseavstand = BigDecimal(110),
            nødvendigUtgift = nødvendigUtgift,
            bompenger = BigDecimal(45),
        )

    private val svarFramTilTransport =
        mapOf(
            RegelId.SØKER_FØR_REISEN to svar(SvarId.JA),
            RegelId.FORMÅL_MED_REISE_ARBEID to svar(SvarId.JOBBINTERVJU_ANNET_STED_ENN_BOSTEDET),
            RegelId.REISEAVSTAND_MINST_50_KM_HVER_VEI to svar(SvarId.JA),
        )
    private val dokumentertUtgift = RegelId.ROAH_HAR_DOKUMENTERTE_UTGIFTER_TIL_REISEN to svar(SvarId.JA)
    private val reiseMedOffentligTransport =
        LagreReiseArbeidVilkår(
            reisedato = reisedato,
            svar = svarFramTilTransport + (RegelId.ROAH_KAN_REISE_MED_OFFENTLIG_TRANSPORT to svar(SvarId.JA)) + dokumentertUtgift,
            fakta = offentligTransport,
        )
    private val svarUtenOffentligTransport =
        svarFramTilTransport + (RegelId.ROAH_KAN_REISE_MED_OFFENTLIG_TRANSPORT to svar(SvarId.NEI, begrunnelse = "Ingen avganger"))
    private val reiseMedBil =
        LagreReiseArbeidVilkår(
            reisedato = reisedato,
            svar = svarUtenOffentligTransport + (RegelId.ROAH_KAN_BENYTTE_PRIVAT_BIL to svar(SvarId.JA)),
            fakta = bil,
        )
    private val reiseMedAnnetFormål =
        LagreReiseArbeidVilkår(
            reisedato = reisedato,
            svar =
                mapOf(
                    RegelId.SØKER_FØR_REISEN to svar(SvarId.JA),
                    RegelId.FORMÅL_MED_REISE_ARBEID to svar(SvarId.ANNET_REISEFORMÅL, begrunnelse = "Privat reise"),
                ),
            fakta = utenTransport,
        )

    @BeforeEach
    fun setUp() {
        unleashService.mockIsEnabled(Toggle.KAN_BEHANDLE_REISE_ARBEID, value = true)
        opprettBehandling(id = behandlingId)
    }

    @Test
    fun `regelendepunktet gir regelstruktur uten spørsmål og svartekster`() {
        klient
            .get("/api/vilkar/reise-arbeid/regler")
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.SØKER_FØR_REISEN.spørsmål")
            .doesNotHaveJsonPath()
            .jsonPath("$.FORMÅL_MED_REISE_ARBEID.svaralternativer[?(@.svarId == 'ANNET_REISEFORMÅL')].tekst")
            .doesNotExist()
            .jsonPath("$.ROAH_HAR_DOKUMENTERTE_UTGIFTER_TIL_REISEN.svaralternativer[?(@.svarId == 'JA')].tilhørendeFaktaType")
            .isEqualTo(listOf("REISE_ARBEID_OFFENTLIG_TRANSPORT"))
    }

    @Test
    fun `kan lagre flere reiser samme dag og endre eller slette dem uavhengig`() {
        assertThat(hentReiser()).isEmpty()
        val første = klient.post(url, reiseMedAnnetFormål).expectOkWithBody<ReiseArbeidVilkårDto>()
        val andre = klient.post(url, reiseMedOffentligTransport).expectOkWithBody<ReiseArbeidVilkårDto>()

        assertThat(første.id).isNotEqualTo(andre.id)
        assertThat(første.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(første.fakta).isEqualTo(utenTransport)
        assertThat(andre.resultat).isEqualTo(Vilkårsresultat.OPPFYLT)
        assertThat(andre.fakta).isEqualTo(offentligTransport)
        assertThat(andre.status).isEqualTo(VilkårStatus.NY)
        assertThat(hentReiser()).containsExactlyInAnyOrder(første, andre)

        val oppdateringsrespons = klient.put("$url/${andre.id}", reiseMedBil)
        oppdateringsrespons
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.fakta.totalReiseavstand")
            .isEqualTo(110)
        val oppdatert = oppdateringsrespons.expectOkWithBody<ReiseArbeidVilkårDto>()
        assertThat(oppdatert.id).isEqualTo(andre.id)
        assertThat(oppdatert.fakta).isEqualTo(bil)
        assertThat(oppdatert.status).isEqualTo(VilkårStatus.NY)
        assertThat(oppdatert.delvilkårsett.flatMap { it.vurderinger }.map { it.regelId })
            .doesNotContain(RegelId.ROAH_HAR_DOKUMENTERTE_UTGIFTER_TIL_REISEN)

        klient
            .delete("$url/${første.id}", SlettReiseArbeidVilkår(kommentar = "Reisen ble avlyst"))
            .expectStatus()
            .isBadRequest
        val slettet = klient.delete("$url/${første.id}", SlettReiseArbeidVilkår()).expectOkWithBody<SlettReiseArbeidVilkårResultat>()
        assertThat(slettet.slettetPermanent).isTrue()
        assertThat(slettet.vilkår).isEqualTo(første)
        assertThat(hentReiser()).containsExactly(oppdatert)
    }

    @Test
    fun `taxireise bevarer fakta og lange begrunnelser ved lagring og henting`() {
        val langBegrunnelse = "Begrunnelse for reisen. ".repeat(100)
        val fakta =
            FaktaReiseArbeidTaxiDto(
                adresse = "Reiseveien 4",
                utgifterTaxi = BigDecimal(900),
                nødvendigUtgift = nødvendigUtgift,
                begrunnelse = langBegrunnelse,
            )
        val request =
            LagreReiseArbeidVilkår(
                reisedato = reisedato,
                svar =
                    svarUtenOffentligTransport +
                        (RegelId.ROAH_KAN_BENYTTE_PRIVAT_BIL to svar(SvarId.NEI, begrunnelse = langBegrunnelse)) +
                        (RegelId.ROAH_BENYTTET_TAXI to svar(SvarId.JA)),
                fakta = fakta,
            )

        val respons = klient.post(url, request)
        respons
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.fakta.type")
            .isEqualTo("REISE_ARBEID_TAXI")
            .jsonPath("$.fakta.utgifterTaxi")
            .isEqualTo(900)
            .jsonPath("$.fakta.adresse")
            .isEqualTo(fakta.adresse)
        val reise = respons.expectOkWithBody<ReiseArbeidVilkårDto>()

        assertThat(reise.fakta).isEqualTo(fakta)
        assertThat(
            reise.delvilkårsett
                .flatMap { it.vurderinger }
                .single { it.regelId == RegelId.ROAH_KAN_BENYTTE_PRIVAT_BIL }
                .begrunnelse,
        ).isEqualTo(langBegrunnelse)
        assertThat(hentReiser()).containsExactly(reise)
    }

    @Test
    fun `avviser uferdige svar og ugyldige reisefakta uten å lagre`() {
        klient
            .post(url, reiseMedAnnetFormål.copy(fakta = utenTransport.copy(adresse = "  ")))
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "Skriv inn adressen brukeren skal reise til")
        klient.post(url, reiseMedOffentligTransport.copy(fakta = utenTransport)).expectStatus().isBadRequest
        klient.post(url, reiseMedOffentligTransport.copy(svar = emptyMap())).expectStatus().isBadRequest
        val faktaMedUgyldigSvar =
            offentligTransport.copy(
                nødvendigUtgift = nødvendigUtgift.copy(erUtgiftenNødvendig = SvarJaNei.NEI_IMPLISITT),
            )
        klient
            .post(url, reiseMedOffentligTransport.copy(fakta = faktaMedUgyldigSvar))
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "erUtgiftenNødvendig må være JA eller NEI")
        klient
            .post(url, reiseMedOffentligTransport.copy(fakta = offentligTransport.copy(utgifterOffentligTransport = BigDecimal.ZERO)))
            .expectStatus()
            .isBadRequest
        assertThat(hentReiser()).isEmpty()

        val reise = klient.post(url, reiseMedOffentligTransport).expectOkWithBody<ReiseArbeidVilkårDto>()
        klient.put("$url/${reise.id}", reiseMedOffentligTransport.copy(fakta = bil)).expectStatus().isBadRequest
        klient.put("$url/${reise.id}", reiseMedBil.copy(svar = reiseMedBil.svar + dokumentertUtgift)).expectStatus().isBadRequest
        assertThat(hentReiser()).containsExactly(reise)
    }

    @Test
    fun `avviser sletting av vilkår med feil behandling eller type`() {
        val reise = klient.post(url, reiseMedOffentligTransport).expectOkWithBody<ReiseArbeidVilkårDto>()
        val annenBehandlingId = opprettBehandling()
        val feilType = vilkårRepository.insert(vilkår(behandlingId = behandlingId, type = VilkårType.PASS_BARN))

        klient
            .delete("/api/vilkar/reise-arbeid/$annenBehandlingId/${reise.id}", SlettReiseArbeidVilkår())
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "Fant ikke et aktivt reisevilkår i behandlingen")
        klient
            .delete("$url/${feilType.id}", SlettReiseArbeidVilkår())
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "Fant ikke et aktivt reisevilkår i behandlingen")

        assertThat(vilkårRepository.existsById(feilType.id)).isTrue()
        assertThat(hentReiser()).containsExactly(reise)
    }

    @Test
    fun `kan lese men ikke slette når behandling av reise til arbeid er slått av`() {
        val reise = klient.post(url, reiseMedOffentligTransport).expectOkWithBody<ReiseArbeidVilkårDto>()
        unleashService.mockIsEnabled(Toggle.KAN_BEHANDLE_REISE_ARBEID, value = false)

        klient
            .delete("$url/${reise.id}", SlettReiseArbeidVilkår())
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "Behandling av reise til arbeid er ikke aktivert")
        assertThat(hentReiser()).containsExactly(reise)
    }

    @Test
    fun `avviser oppdatering etter vilkårssteget`() {
        val behandlingEtterVilkårssteget = opprettBehandling(steg = StegType.BEREGNE_YTELSE)
        val reise =
            vilkårRepository.insert(
                vilkår(behandlingId = behandlingEtterVilkårssteget, type = VilkårType.REISE_ARBEID, fom = reisedato, tom = reisedato),
            )

        klient
            .put("/api/vilkar/reise-arbeid/$behandlingEtterVilkårssteget/${reise.id}", reiseMedAnnetFormål)
            .expectProblemDetail(HttpStatus.BAD_REQUEST, "Reisevilkår kan bare endres på vilkårssteget")
    }

    @Test
    fun `kopiert vilkår blir endret ved oppdatering og slettemarkert med kommentar`() {
        val eksisterende =
            vilkårRepository.insert(
                vilkår(
                    behandlingId = opprettBehandling(),
                    type = VilkårType.REISE_ARBEID,
                    fom = reisedato,
                    tom = reisedato,
                    fakta = FaktaReiseArbeidUbestemt(adresse = utenTransport.adresse),
                ).kopierTilBehandling(nyBehandlingId = behandlingId),
            )
        assertThat(hentReiser().single().status).isEqualTo(VilkårStatus.UENDRET)

        val nyReisedato = 6 januar 2026
        val vilkårUrl = "$url/${eksisterende.id}"
        val oppdatert =
            klient.put(vilkårUrl, reiseMedAnnetFormål.copy(reisedato = nyReisedato)).expectOkWithBody<ReiseArbeidVilkårDto>()
        assertThat(oppdatert.status).isEqualTo(VilkårStatus.ENDRET)
        val lagret = vilkårRepository.findById(eksisterende.id).orElseThrow()
        assertThat(lagret.status).isEqualTo(VilkårStatus.ENDRET)
        assertThat(lagret.globalId).isEqualTo(eksisterende.globalId)
        assertThat(lagret.opphavsvilkår).isEqualTo(eksisterende.opphavsvilkår)
        assertThat(lagret.fom).isEqualTo(nyReisedato)
        assertThat(lagret.tom).isEqualTo(nyReisedato)

        val kommentar = "Begrunnelse for sletting. ".repeat(100)
        klient.delete(vilkårUrl, SlettReiseArbeidVilkår()).expectStatus().isBadRequest
        val slettet =
            klient
                .delete(
                    vilkårUrl,
                    SlettReiseArbeidVilkår(kommentar = kommentar),
                ).expectOkWithBody<SlettReiseArbeidVilkårResultat>()
        assertThat(slettet.slettetPermanent).isFalse()
        assertThat(slettet.vilkår.id).isEqualTo(eksisterende.id)
        assertThat(slettet.vilkår.status).isEqualTo(VilkårStatus.SLETTET)
        assertThat(slettet.vilkår.resultat).isEqualTo(Vilkårsresultat.SLETTET)
        assertThat(slettet.vilkår.slettetKommentar).isEqualTo(kommentar)
        assertThat(hentReiser()).containsExactly(slettet.vilkår)
    }

    private fun hentReiser() = klient.get(url).expectOkWithBody<Array<ReiseArbeidVilkårDto>>()

    private fun opprettBehandling(
        steg: StegType = StegType.VILKÅR,
        id: BehandlingId = BehandlingId.random(),
    ): BehandlingId {
        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(
                behandling = behandling(id = id, steg = steg),
                stønadstype = Stønadstype.REISE_ARBEID,
                identer = setOf(PersonIdent(FnrGenerator.generer())),
            )
        opprettOgTilordneOppgaveForBehandling(behandling.id)
        return behandling.id
    }

    private fun svar(
        svar: SvarId,
        begrunnelse: String? = null,
    ) = SvarOgBegrunnelse(svar = svar, begrunnelse = begrunnelse)
}
