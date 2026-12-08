package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.fagsak.domain.PersonIdent
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectProblemDetail
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.opprettOgTilordneOppgaveForBehandling
import no.nav.tilleggsstonader.sak.integrasjonstest.gjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.util.FileUtil.assertFileJsonIsEqual
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.util.vilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaROAHUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårStatus
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.DelvilkårDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SlettVilkårRequest
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SvarOgBegrunnelseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.ROAHTestUtil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.LagreVilkårROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.SlettVilkårRequestDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.VilkårROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.SlettVikårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.VilkårperiodeDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.time.LocalDate

class ROAHVilkårControllerTest : CleanDatabaseIntegrationTest() {
    val ident = "12345678910"

    @Autowired
    private lateinit var vilkårRepository: VilkårRepository

    @Test
    fun `skal lagre og oppdatere paraplyvilkår med datoer, adresser og egen vurdering`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)

        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))

        assertThat(paraply.resultat).isEqualTo(Vilkårsresultat.OPPFYLT)
        assertThat(paraply.status).isEqualTo(VilkårStatus.NY)
        assertThat(paraply.fakta).isEqualTo(
            FaktaMidlertidigBostedDto(
                fraAdresse = "Adresse 1",
                tilAdresse = "Adresse 2",
                antallHjemreiserOrdinærKvote = 6,
                begrunnelseAntallHjemreiser = "Begrunnelse",
            ),
        )
        assertThat(paraply).isEqualTo(
            vilkårKall
                .hentVilkår(behandling.id)
                .single()
                .paraplyvilkår
                .single(),
        )

        val oppdatert =
            vilkårKall.oppdaterParaplyvilkår(
                lagreVilkår = paraplyvilkår(aktivitet.globalId, fraAdresse = "Adresse 3"),
                vilkårId = paraply.id,
                behandlingId = behandling.id,
            )

        assertThat(oppdatert.id).isEqualTo(paraply.id)
        assertThat(oppdatert).isEqualTo(
            vilkårKall
                .hentVilkår(behandling.id)
                .single()
                .paraplyvilkår
                .single(),
        )
        assertThat(oppdatert.fakta).isEqualTo(
            FaktaMidlertidigBostedDto(
                fraAdresse = "Adresse 3",
                tilAdresse = "Adresse 2",
                antallHjemreiserOrdinærKvote = 6,
                begrunnelseAntallHjemreiser = "Begrunnelse",
            ),
        )
    }

    @Test
    fun `henting gir reiser og paraplyvilkår med samme innhold som da de ble lagret`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))
        val reise = vilkårKall.opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId))

        val hentet = vilkårKall.hentVilkår(behandling.id).single()

        assertThat(hentet.aktivitetId).isEqualTo(aktivitet.globalId)
        assertThat(hentet.paraplyvilkår).containsExactly(reise)
        assertThat(hentet.paraplyvilkår.single().id).isEqualTo(paraply.id)
        assertThat(hentet.paraplyvilkår.single().reiser).hasSize(1)
        assertThat(
            hentet.paraplyvilkår
                .single()
                .reiser
                .single()
                .id,
        ).isEqualTo(reise.reiser.single().id)
    }

    @Test
    fun `henting legger reisene under riktig paraplyvilkår for hver aktivitet`() {
        val fomFørste = 1 januar 2026
        val tomFørste = 28 februar 2026
        val fomAndre = 1 mars 2026
        val tomAndre = 31 mars 2026
        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(
                behandling = behandling(),
                stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                identer = setOf(PersonIdent(ident = ident)),
            )
        opprettOgTilordneOppgaveForBehandling(behandling.id)
        gjennomførBehandlingsløp(ident = ident, behandlingId = behandling.id, tilSteg = StegType.VILKÅR) {
            aktivitet {
                opprett { aktivitetTiltakTsoReiseTilOppstart(fomFørste, tomFørste) }
                opprett { aktivitetTiltakTsoReiseTilOppstart(fomAndre, tomAndre) }
            }
            målgruppe { opprett { målgruppeAAP(fomFørste, tomAndre) } }
        }
        val aktiviteter =
            kall.vilkårperiode
                .hentForBehandling(behandling.id)
                .vilkårperioder.aktiviteter
                .sortedBy { it.fom }
        val paraplyFørste =
            vilkårKall.opprettParaplyvilkår(
                behandlingId = behandling.id,
                dto = paraplyvilkår(aktivitetId = aktiviteter[0].globalId, fom = fomFørste, tom = tomFørste),
            )
        val paraplyAndre =
            vilkårKall.opprettParaplyvilkår(
                behandlingId = behandling.id,
                dto = paraplyvilkår(aktivitetId = aktiviteter[1].globalId, fom = fomAndre, tom = tomAndre),
            )
        val reiseFørste =
            vilkårKall.opprettVilkår(
                behandlingId = behandling.id,
                dto = reise(aktivitetId = aktiviteter[0].globalId, parentVilkår = paraplyFørste.globalId!!, fom = fomFørste),
            )
        val reiseAndre =
            vilkårKall.opprettVilkår(
                behandlingId = behandling.id,
                dto = reise(aktivitetId = aktiviteter[1].globalId, parentVilkår = paraplyAndre.globalId!!, fom = fomAndre),
            )

        val hentet = vilkårKall.hentVilkår(behandling.id)

        assertThat(hentet).hasSize(2)
        assertThat(hentet.single { it.aktivitetId == aktiviteter[0].globalId }.paraplyvilkår)
            .containsExactly(reiseFørste)
        assertThat(hentet.single { it.aktivitetId == aktiviteter[1].globalId }.paraplyvilkår)
            .containsExactly(reiseAndre)
    }

    @Test
    fun `reise er ikke oppfylt når paraplyen ikke er oppfylt, og oppfylt igjen når paraplyen endres`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))
        val reise = vilkårKall.opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId))
        assertThat(reise.reiser.single().resultat).isEqualTo(Vilkårsresultat.OPPFYLT)

        val ikkeOppfyltParaply =
            vilkårKall.oppdaterParaplyvilkår(
                lagreVilkår = paraplyvilkår(aktivitet.globalId, svar = ROAHTestUtil.ikkeOppfylteSvarMidlertidigBostedDto()),
                vilkårId = paraply.id,
                behandlingId = behandling.id,
            )
        assertThat(ikkeOppfyltParaply.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(ikkeOppfyltParaply.reiser.single().resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(resultatTilReise(behandling.id, reise.reiser.single().id)).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)

        val reiseOppdatertUnderIkkeOppfyltParaply =
            vilkårKall.oppdaterVilkår(reise(aktivitet.globalId, paraply.globalId), reise.reiser.single().id, behandling.id)
        assertThat(reiseOppdatertUnderIkkeOppfyltParaply.reiser.single().resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)

        vilkårKall.oppdaterParaplyvilkår(paraplyvilkår(aktivitet.globalId), paraply.id, behandling.id)
        assertThat(resultatTilReise(behandling.id, reise.reiser.single().id)).isEqualTo(Vilkårsresultat.OPPFYLT)
    }

    @Test
    fun `skal avvise ugyldig paraplyreferanse uten å ekkoe verdier`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val (annenBehandling, annenAktivitet) = opprettBehandlingMedAktivitet("12345678911")
        val api = vilkårKall.apiRespons

        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId, tom = 31 januar 2026))
        val vanligReise = vilkårKall.opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId))
        val paraplyIAnnenBehandling =
            vilkårKall.opprettParaplyvilkår(annenBehandling.id, paraplyvilkår(annenAktivitet.globalId))

        // Ukjent vilkår
        api
            .opprettVilkår(behandling.id, reise(aktivitet.globalId, VilkårGlobalId.random()))
            .expectProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Paraplyvilkåret finnes ikke i behandlingen")
        // Paraply i annen behandling
        api
            .opprettVilkår(behandling.id, reise(aktivitet.globalId, paraplyIAnnenBehandling.globalId))
            .expectProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Paraplyvilkåret finnes ikke i behandlingen")
        // Vilkår som ikke er en paraply
        api
            .opprettVilkår(behandling.id, reise(aktivitet.globalId, vanligReise.reiser.single().globalId!!))
            .expectProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Paraplyvilkåret finnes ikke i behandlingen")
        // Reise som refererer til seg selv
        api
            .oppdaterVilkår(
                reise(aktivitet.globalId, vanligReise.reiser.single().globalId!!),
                vanligReise.reiser.single().id,
                behandling.id,
            ).expectProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Paraplyvilkåret finnes ikke i behandlingen")
        // Reise kan ikke overskrive et paraplyvilkår
        val annenParaply =
            vilkårKall.opprettParaplyvilkår(
                behandling.id,
                paraplyvilkår(aktivitet.globalId, fom = 1 februar 2026, tom = 28 februar 2026),
            )
        api
            .oppdaterVilkår(reise(aktivitet.globalId, annenParaply.globalId, fom = 1 februar 2026), paraply.id, behandling.id)
            .expectProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Kan ikke endre mellom reise og paraplyvilkår")
    }

    @Test
    fun `reiser må være innenfor perioden hvor bruker bor borte`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply =
            vilkårKall.opprettParaplyvilkår(
                behandling.id,
                paraplyvilkår(aktivitet.globalId),
            )
        val melding = "Alle reiser må være innenfor perioden hvor bruker bor borte. Endre perioden eller reisen."

        vilkårKall.opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId, fom = 1 februar 2026))
        vilkårKall.oppdaterParaplyvilkår(
            lagreVilkår = paraplyvilkår(aktivitet.globalId, fom = 1 februar 2026, tom = 28 februar 2026),
            vilkårId = paraply.id,
            behandlingId = behandling.id,
        )

        vilkårKall.opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId, fom = 28 februar 2026))

        vilkårKall.apiRespons
            .opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId, fom = 31 januar 2026))
            .expectProblemDetail(HttpStatus.BAD_REQUEST, melding)
        vilkårKall.apiRespons
            .opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId, fom = 1 mars 2026))
            .expectProblemDetail(HttpStatus.BAD_REQUEST, melding)
        vilkårKall.apiRespons
            .oppdaterVilkår(
                paraplyvilkår(aktivitet.globalId, fom = 1 mars 2026, tom = 31 mars 2026),
                paraply.id,
                behandling.id,
            ).expectProblemDetail(
                HttpStatus.BAD_REQUEST,
                "Alle reiser må være innenfor perioden hvor bruker bor borte. Endre perioden eller reisen.",
            )
    }

    @Test
    fun `skal ikke kunne lagre overlappende paraplyvilkår på samme aktivitet`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        vilkårKall.opprettParaplyvilkår(
            behandling.id,
            paraplyvilkår(aktivitet.globalId, fom = 1 februar 2026, tom = 15 februar 2026),
        )

        vilkårKall.opprettParaplyvilkår(
            behandling.id,
            paraplyvilkår(aktivitet.globalId, fom = 16 februar 2026, tom = 28 februar 2026),
        )
        vilkårKall.apiRespons
            .opprettVilkår(
                behandling.id,
                paraplyvilkår(aktivitet.globalId, fom = 15 februar 2026, tom = 20 februar 2026),
            ).expectProblemDetail(
                HttpStatus.BAD_REQUEST,
                "Perioden hvor bruker bor borte overlapper med en annen periode hvor bruker bor borte på samme aktivitet",
            )
    }

    @Test
    fun `skal ikke kunne overskrive vilkår av en annen type`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))
        val dagligReise = vilkårRepository.insert(vilkår(behandlingId = behandling.id, type = VilkårType.DAGLIG_REISE))

        vilkårKall.apiRespons
            .oppdaterVilkår(reise(aktivitet.globalId, paraply.globalId), dagligReise.id, behandling.id)
            .expectProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Vilkåret er ikke et vilkår for reise oppstart, avslutning og hjemreise",
            )
        assertThat(vilkårRepository.findByIdOrThrow(dagligReise.id).type).isEqualTo(VilkårType.DAGLIG_REISE)
    }

    @Test
    fun `skal ikke kunne slette vilkår av en annen type`() {
        val (behandling, _) = opprettBehandlingMedAktivitet(ident)
        val dagligReise = vilkårRepository.insert(vilkår(behandlingId = behandling.id, type = VilkårType.DAGLIG_REISE))

        vilkårKall.apiRespons
            .slettVilkår(behandling.id, dagligReise.id, SlettVilkårRequestDto())
            .expectProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Vilkåret er ikke et vilkår for reise oppstart, avslutning og hjemreise",
            )
        assertThat(vilkårRepository.findByIdOrThrow(dagligReise.id).status).isNotEqualTo(VilkårStatus.SLETTET)
    }

    @Test
    fun `skal hente alle regler som tilhører reise oppstart avslutning og hjemreise`() {
        val regelstruktur = kall.vilkårReiseOppstartAvslutningHjemreise.regler()

        assertFileJsonIsEqual("vilkår/regelstruktur/REISE_OPPSTART_AVSLUTNING_HJEMREISE.json", regelstruktur)
    }

    @Test
    fun `skal kunne lagre, endre og slette reise med offentlig transport`() {
        val fom = 1 januar 2026
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)

        val paraply =
            kall.vilkårReiseOppstartAvslutningHjemreise.opprettParaplyvilkår(
                behandling.id,
                paraplyvilkår(aktivitet.globalId),
            )

        val nyttVilkår = reise(aktivitetId = aktivitet.globalId, parentVilkår = paraply.globalId!!, fom = fom)

        val opprettetVilkår = kall.vilkårReiseOppstartAvslutningHjemreise.opprettVilkår(behandling.id, nyttVilkår)

        assertThat(opprettetVilkår.reiser.single().resultat).isEqualTo(Vilkårsresultat.OPPFYLT)
        assertThat(opprettetVilkår.reiser.single().status).isEqualTo(VilkårStatus.NY)
        assertLagretVilkår(lagreVilkårRequest = nyttVilkår, resultat = opprettetVilkår.reiser.single(), forventetTom = nyttVilkår.fom)
        assertThat(opprettetVilkår).isEqualTo(
            vilkårKall
                .hentVilkår(behandling.id)
                .single()
                .paraplyvilkår
                .single(),
        )

        val oppdatertVilkår =
            nyttVilkår.copy(
                fakta =
                    offentligTransport(BigDecimal.valueOf(150)),
            )

        val resultatOppdatert =
            kall.vilkårReiseOppstartAvslutningHjemreise.oppdaterVilkår(
                lagreVilkår = oppdatertVilkår,
                vilkårId = opprettetVilkår.reiser.single().id,
                behandlingId = behandling.id,
            )

        assertThat(resultatOppdatert.reiser.single().resultat).isEqualTo(Vilkårsresultat.OPPFYLT)
        assertThat(resultatOppdatert.reiser.single().status).isEqualTo(VilkårStatus.NY)
        assertLagretVilkår(oppdatertVilkår, resultatOppdatert.reiser.single(), forventetTom = oppdatertVilkår.fom)
        assertThat(resultatOppdatert).isEqualTo(
            vilkårKall
                .hentVilkår(behandling.id)
                .single()
                .paraplyvilkår
                .single(),
        )

        val resultatSlettet =
            kall.vilkårReiseOppstartAvslutningHjemreise.slettVilkår(
                behandlingId = behandling.id,
                vilkårId = resultatOppdatert.reiser.single().id,
                dto = SlettVilkårRequestDto(),
            )

        assertThat(resultatSlettet.slettetPermanent).isTrue
        assertThat(resultatSlettet.paraplyvilkår).isNotNull
        assertThat(resultatSlettet.paraplyvilkår!!.reiser).isEmpty()

        val hentedeVilkår = kall.vilkårReiseOppstartAvslutningHjemreise.hentVilkår(behandling.id)
        assertThat(hentedeVilkår.flatMap { aktivitet -> aktivitet.paraplyvilkår.flatMap { it.reiser } }).isEmpty()
    }

    private val vilkårKall get() = kall.vilkårReiseOppstartAvslutningHjemreise

    @Test
    fun `skal ikke kunne slette paraplyvilkår som har reiser, men kan slette det etter at reisene er slettet`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))
        val reise = vilkårKall.opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId))

        vilkårKall.apiRespons
            .slettVilkår(behandling.id, paraply.id, SlettVilkårRequestDto())
            .expectProblemDetail(
                HttpStatus.BAD_REQUEST,
                "Perioden hvor bruker bor borte har reiser knyttet til seg og kan ikke slettes. Slett reisene først.",
            )
        assertThat(vilkårRepository.findByIdOrThrow(paraply.id).status).isEqualTo(VilkårStatus.NY)

        vilkårKall.slettVilkår(behandling.id, reise.reiser.single().id, SlettVilkårRequestDto())
        val resultat = vilkårKall.slettVilkår(behandling.id, paraply.id, SlettVilkårRequestDto())

        assertThat(resultat.slettetPermanent).isTrue
        assertThat(resultat.paraplyvilkår).isNull()
    }

    @Test
    fun `slettemarkert reise under paraply som ikke er oppfylt, får resultat slettet i svaret`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply =
            vilkårKall.opprettParaplyvilkår(
                behandling.id,
                paraplyvilkår(aktivitet.globalId, svar = ROAHTestUtil.ikkeOppfylteSvarMidlertidigBostedDto()),
            )
        // En kopiert reise (status UENDRET) slettemarkeres i stedet for å slettes permanent
        val kopiertReise =
            vilkårRepository.insert(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    status = VilkårStatus.UENDRET,
                    parentVilkår = paraply.globalId,
                    fom = 10 januar 2026,
                    tom = 10 januar 2026,
                    fakta =
                        FaktaROAHUbestemt(
                            reiseId = ReiseId.random(),
                            aktivitetId = aktivitet.globalId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                        ),
                ),
            )

        val resultat = vilkårKall.slettVilkår(behandling.id, kopiertReise.id, SlettVilkårRequestDto(kommentar = "Feilregistrert"))

        assertThat(resultat.slettetPermanent).isFalse
        assertThat(
            resultat.paraplyvilkår!!
                .reiser
                .single()
                .resultat,
        ).isEqualTo(Vilkårsresultat.SLETTET)
    }

    @Test
    fun `kopiert paraplyvilkår med slettemarkerte reiser kan slettemarkeres`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))
        // Et kopiert paraplyvilkår (status UENDRET) slettemarkeres i stedet for å slettes permanent
        vilkårRepository.update(vilkårRepository.findByIdOrThrow(paraply.id).copy(status = VilkårStatus.UENDRET))
        val kopiertReise =
            vilkårRepository.insert(
                vilkår(
                    behandlingId = behandling.id,
                    type = VilkårType.ROAH_OPPSTART_AVSLUTNING,
                    status = VilkårStatus.UENDRET,
                    parentVilkår = paraply.globalId,
                    fom = 10 januar 2026,
                    tom = 10 januar 2026,
                    fakta =
                        FaktaROAHUbestemt(
                            reiseId = ReiseId.random(),
                            aktivitetId = aktivitet.globalId,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                        ),
                ),
            )
        vilkårKall.slettVilkår(behandling.id, kopiertReise.id, SlettVilkårRequestDto(kommentar = "Feilregistrert"))

        val resultat = vilkårKall.slettVilkår(behandling.id, paraply.id, SlettVilkårRequestDto(kommentar = "Feilregistrert"))

        assertThat(resultat.slettetPermanent).isFalse
        assertThat(resultat.paraplyvilkår!!.resultat).isEqualTo(Vilkårsresultat.SLETTET)
        assertThat(vilkårRepository.findByIdOrThrow(paraply.id).status).isEqualTo(VilkårStatus.SLETTET)
    }

    @Test
    fun `skal ikke kunne slette ROAH-vilkår via det generelle vilkår-endepunktet`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        val paraply = vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))
        val reise = vilkårKall.opprettVilkår(behandling.id, reise(aktivitet.globalId, paraply.globalId))

        listOf(paraply.id, reise.reiser.single().id).forEach { vilkårId ->
            kall.vilkår.apiRespons
                .slettVilkår(SlettVilkårRequest(id = vilkårId, behandlingId = behandling.id))
                .expectProblemDetail(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Vilkår for denne stønadstypen kan ikke slettes her",
                )
            assertThat(vilkårRepository.findByIdOrThrow(vilkårId).status).isEqualTo(VilkårStatus.NY)
        }
    }

    @Test
    fun `skal ikke kunne slette aktivitet som har ROAH-vilkår`() {
        val (behandling, aktivitet) = opprettBehandlingMedAktivitet(ident)
        vilkårKall.opprettParaplyvilkår(behandling.id, paraplyvilkår(aktivitet.globalId))
        // Aktiviteter kan bare endres i steget for inngangsvilkår, mens ROAH-vilkår opprettes i vilkårsteget
        testoppsettService.oppdater(testoppsettService.hentBehandling(behandling.id).copy(steg = StegType.INNGANGSVILKÅR))

        kall.vilkårperiode.apiRespons
            .slett(aktivitet.id, SlettVikårperiode(behandling.id))
            .expectProblemDetail(
                HttpStatus.BAD_REQUEST,
                "Aktiviteten har vilkår knyttet til seg og kan ikke slettes eller endres til ikke oppfylt",
            )
    }

    private fun opprettBehandlingMedAktivitet(ident: String): Pair<Behandling, VilkårperiodeDto> {
        val fom = 1 januar 2026
        val tom = 31 mars 2026
        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(
                behandling = behandling(),
                stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                identer = setOf(PersonIdent(ident = ident)),
            )
        opprettOgTilordneOppgaveForBehandling(behandling.id)
        gjennomførBehandlingsløp(ident = ident, behandlingId = behandling.id, tilSteg = StegType.VILKÅR) {
            aktivitet { opprett { aktivitetTiltakTsoReiseTilOppstart(fom, tom) } }
            målgruppe { opprett { målgruppeAAP(fom, tom) } }
        }
        val aktivitet =
            kall.vilkårperiode
                .hentForBehandling(behandling.id)
                .vilkårperioder.aktiviteter
                .single()
        return behandling to aktivitet
    }

    private fun reise(
        aktivitetId: VilkårperiodeGlobalId,
        parentVilkår: VilkårGlobalId? = null,
        fom: LocalDate = 1 januar 2026,
    ) = LagreVilkårROAHReiseDto(
        fom = fom,
        tom = null,
        reiseId = ReiseId.random(),
        svar = ROAHTestUtil.oppfylteSvarOppstartAvslutningOffentligTransportDto(),
        fakta = offentligTransport(BigDecimal.valueOf(100)),
        parentVilkår = parentVilkår ?: VilkårGlobalId.random(),
    )

    private fun resultatTilReise(
        behandlingId: BehandlingId,
        vilkårId: VilkårId,
    ) = vilkårKall
        .hentVilkår(behandlingId)
        .single()
        .paraplyvilkår
        .flatMap { it.reiser }
        .single { it.id == vilkårId }
        .resultat

    private fun paraplyvilkår(
        aktivitetId: VilkårperiodeGlobalId,
        fraAdresse: String = "Adresse 1",
        svar: Map<RegelId, SvarOgBegrunnelseDto> = ROAHTestUtil.oppfylteSvarMidlertidigBostedDto(),
        fom: LocalDate = 1 januar 2026,
        tom: LocalDate = 31 mars 2026,
    ) = LagreVilkårMidlertidigBostedDto(
        fom = fom,
        tom = tom,
        aktivitetId = aktivitetId,
        svar = svar,
        fakta =
            FaktaMidlertidigBostedDto(
                fraAdresse = fraAdresse,
                tilAdresse = "Adresse 2",
                antallHjemreiserOrdinærKvote = 6,
                begrunnelseAntallHjemreiser = "Begrunnelse",
            ),
    )

    private fun assertLagretVilkår(
        lagreVilkårRequest: LagreVilkårROAHReiseDto,
        resultat: VilkårROAHReiseDto,
        forventetTom: LocalDate? = lagreVilkårRequest.tom,
    ) {
        assertThat(resultat.fom).isEqualTo(lagreVilkårRequest.fom)
        assertThat(resultat.tom).isEqualTo(forventetTom)
        assertThat(resultat.fakta).isEqualTo(lagreVilkårRequest.fakta)
        assertThat(resultat.delvilkårsett).hasSize(1)

        assertAlleSvarHarFåttVurdering(delvilkår = resultat.delvilkårsett, svar = lagreVilkårRequest.svar)
    }

    private fun assertAlleSvarHarFåttVurdering(
        delvilkår: List<DelvilkårDto>,
        svar: Map<RegelId, SvarOgBegrunnelseDto>,
    ) {
        val brukteRegelIder = delvilkår.flatMap { it.vurderinger.map { vurdering -> vurdering.regelId } }.toSet()

        assertThat(brukteRegelIder).hasSize(svar.size)
    }

    private fun offentligTransport(utgift: BigDecimal) =
        FaktaROAHOffentligTransportDto(
            typeReiseformål = TypeReiseformål.OPPSTART,
            begrunnelse = "buss",
            nødvendigUtgift = NødvendigUtgiftDto(erUtgiftenNødvendig = SvarJaNei.JA, begrunnelse = null),
            utgifterOffentligTransport = utgift,
        )
}
