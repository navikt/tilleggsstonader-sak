package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectProblemDetail
import no.nav.tilleggsstonader.sak.integrasjonstest.opprettBehandlingOgGjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReiseOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReisePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDelperiodePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.LagreVilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.VilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.FaktaDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.LagreVilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.SlettVilkårRequestDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårGlobalId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SvarOgBegrunnelseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.time.LocalDate
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.SlettVilkårRequestDto as SlettDagligReiseRequestDto

class DagligReisePiggdekkVilkårControllerTest : CleanDatabaseIntegrationTest() {
    @Test
    fun `skal kunne lagre, oppdatere og slette piggdekkvilkår`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val privatBil = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)
        val privatBilVilkårGlobalId = privatBil.globalId!!

        val nyttVilkår = lagrePiggdekkDto(privatBilVilkårGlobalId, fom = 10 januar 2026, tom = 20 januar 2026, beløp = BigDecimal("900"))

        val opprettet = kall.vilkårDagligReisePiggdekk.opprettVilkår(behandlingContext.behandlingId, nyttVilkår)
        assertThat(opprettet.privatBilVilkårGlobalId).isEqualTo(privatBilVilkårGlobalId)
        assertThat(opprettet.fakta?.typeOblat).isEqualTo(TypeOblat.SESONGOBLAT)
        assertThat(opprettet.fakta?.beløp).isEqualByComparingTo(BigDecimal("900"))

        val oppdatertDto =
            nyttVilkår.copy(
                fakta =
                    nyttVilkår.fakta!!.copy(
                        typeOblat = TypeOblat.MÅNEDSOBLAT,
                        beløp = BigDecimal("1200"),
                    ),
            )
        val oppdatert = kall.vilkårDagligReisePiggdekk.oppdaterVilkår(oppdatertDto, opprettet.id, behandlingContext.behandlingId)
        assertThat(oppdatert.fakta?.typeOblat).isEqualTo(TypeOblat.MÅNEDSOBLAT)
        assertThat(oppdatert.fakta?.beløp).isEqualByComparingTo(BigDecimal("1200"))
        val gjenlest = kall.vilkårDagligReisePiggdekk.hentVilkår(behandlingContext.behandlingId).single()
        assertThat(gjenlest.privatBilVilkårGlobalId).isEqualTo(privatBilVilkårGlobalId)

        val slettet =
            kall.vilkårDagligReisePiggdekk.slettVilkår(
                behandlingId = behandlingContext.behandlingId,
                vilkårId = oppdatert.id,
                dto = SlettVilkårRequestDto(),
            )
        assertThat(slettet.slettetPermanent).isTrue
        assertThat(slettet.vilkår.privatBilVilkårGlobalId).isEqualTo(privatBilVilkårGlobalId)
        assertThat(kall.vilkårDagligReisePiggdekk.hentVilkår(behandlingContext.behandlingId)).isEmpty()
    }

    @Test
    fun `skal avvise piggdekkvilkår uten privat bil-vilkår`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val privatBil = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)
        val gyldig = lagrePiggdekkDto(privatBil.globalId!!, fom, tom, BigDecimal("900"))
        val forespørselUtenParent =
            mapOf(
                "fom" to fom.toString(),
                "tom" to tom.toString(),
                "svar" to gyldig.svar,
                "fakta" to gyldig.fakta,
            )

        kall.vilkårDagligReisePiggdekk.apiRespons
            .opprettVilkår(behandlingContext.behandlingId, forespørselUtenParent)
            .expectStatus()
            .isBadRequest
    }

    @Test
    fun `skal feile når piggdekkperiode ligger utenfor privat bil-perioden`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val privatBil = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)

        val utenforPeriode = lagrePiggdekkDto(privatBil.globalId!!, fom = 1 januar 2027, tom = 31 januar 2027, beløp = BigDecimal("500"))

        kall.vilkårDagligReisePiggdekk.apiRespons
            .opprettVilkår(behandlingContext.behandlingId, utenforPeriode)
            .expectProblemDetail(
                forventetStatus = HttpStatus.BAD_REQUEST,
                forventetDetail = "Perioden for piggdekkavgift må være innenfor perioden til reisen med privat bil",
            )
    }

    @Test
    fun `skal kunne lagre piggdekkvilkår med nei-svar uten fakta`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val privatBil = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)

        val nyttVilkår =
            lagrePiggdekkDto(
                privatBilVilkårGlobalId = privatBil.globalId!!,
                fom = 10 januar 2026,
                tom = 20 januar 2026,
                beløp = null,
                svarId = SvarId.NEI,
                begrunnelse = "Ikke nødvendig utgift",
            )

        val opprettet = kall.vilkårDagligReisePiggdekk.opprettVilkår(behandlingContext.behandlingId, nyttVilkår)

        assertThat(opprettet.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(opprettet.fakta).isNull()
    }

    @Test
    fun `skal ikke kunne slette privat bil-vilkår som har piggdekkavgift`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val privatBil = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)
        val piggdekk =
            kall.vilkårDagligReisePiggdekk.opprettVilkår(
                behandlingContext.behandlingId,
                lagrePiggdekkDto(privatBil.globalId!!, fom, tom, BigDecimal("900")),
            )

        kall.vilkårDagligReise.apiRespons
            .slettVilkår(behandlingContext.behandlingId, privatBil.id, SlettDagligReiseRequestDto())
            .expectProblemDetail(
                forventetStatus = HttpStatus.BAD_REQUEST,
                forventetDetail = "Reisen har piggdekkavgift knyttet til seg. Slett piggdekkavgiften før du sletter reisen.",
            )

        kall.vilkårDagligReisePiggdekk.slettVilkår(behandlingContext.behandlingId, piggdekk.id, SlettVilkårRequestDto())
        kall.vilkårDagligReise.slettVilkår(behandlingContext.behandlingId, privatBil.id, SlettDagligReiseRequestDto())
        assertThat(kall.vilkårDagligReise.hentVilkår(behandlingContext.behandlingId)).isEmpty()
    }

    @Test
    fun `skal ikke kunne endre privat bil-vilkår slik at piggdekkavgiften havner utenfor`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val privatBil = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)
        kall.vilkårDagligReisePiggdekk.opprettVilkår(
            behandlingContext.behandlingId,
            lagrePiggdekkDto(privatBil.globalId!!, fom = 20 januar 2026, tom = 31 januar 2026, beløp = BigDecimal("900")),
        )

        val kortereReise = lagrePrivatBilDto(behandlingContext.behandlingId, fom, 15 januar 2026)
        kall.vilkårDagligReise.apiRespons
            .oppdaterVilkår(kortereReise, privatBil.id, behandlingContext.behandlingId)
            .expectProblemDetail(
                forventetStatus = HttpStatus.BAD_REQUEST,
                forventetDetail =
                    "Reisen har piggdekkavgift som ligger utenfor den nye perioden. Endre eller slett piggdekkavgiften først.",
            )

        val offentligTransport =
            kortereReise.copy(
                tom = tom,
                fakta =
                    FaktaDagligReiseOffentligTransportDto(
                        reisedagerPerUke = 5,
                        prisEnkelbillett = 40,
                        prisSyvdagersbillett = null,
                        prisTrettidagersbillett = 800,
                    ),
            )
        kall.vilkårDagligReise.apiRespons
            .oppdaterVilkår(offentligTransport, privatBil.id, behandlingContext.behandlingId)
            .expectProblemDetail(
                forventetStatus = HttpStatus.BAD_REQUEST,
                forventetDetail = "Reisen har piggdekkavgift knyttet til seg. Slett piggdekkavgiften før du endrer type på reisen.",
            )
    }

    private fun opprettDagligReiseBehandling(
        fom: LocalDate,
        tom: LocalDate,
    ) = opprettBehandlingOgGjennomførBehandlingsløp(
        stønadstype = Stønadstype.DAGLIG_REISE_TSO,
        tilSteg = StegType.VILKÅR,
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakTso(fom = fom, tom = tom)
            }
        }
        målgruppe {
            opprett {
                målgruppeAAP(fom = fom, tom = tom)
            }
        }
    }

    private fun opprettPrivatBilVilkår(
        behandlingId: BehandlingId,
        fom: LocalDate,
        tom: LocalDate,
    ): VilkårDagligReiseDto =
        kall.vilkårDagligReise.opprettVilkår(
            behandlingId = behandlingId,
            dto = lagrePrivatBilDto(behandlingId, fom, tom),
        )

    private fun lagrePrivatBilDto(
        behandlingId: BehandlingId,
        fom: LocalDate,
        tom: LocalDate,
    ): LagreVilkårDagligReiseDto {
        val aktivitet =
            kall.vilkårperiode
                .hentForBehandling(behandlingId)
                .vilkårperioder
                .aktiviteter
                .single()

        return LagreVilkårDagligReiseDto(
            fom = fom,
            tom = tom,
            adresse = "Tiltaksveien 1",
            reiseId = dummyReiseId,
            svar =
                mapOf(
                    RegelId.AVSTAND_OVER_SEKS_KM to SvarOgBegrunnelseDto(svar = SvarId.JA, begrunnelse = "Mer enn 6 km"),
                    RegelId.KAN_REISE_MED_OFFENTLIG_TRANSPORT to
                        SvarOgBegrunnelseDto(
                            svar = SvarId.NEI,
                            begrunnelse = "Ikke et realistisk alternativ",
                        ),
                    RegelId.KAN_KJØRE_MED_EGEN_BIL to SvarOgBegrunnelseDto(svar = SvarId.JA),
                ),
            fakta =
                FaktaDagligReisePrivatBilDto(
                    totalReiseavstand = BigDecimal("20"),
                    faktaDelperioder =
                        listOf(
                            FaktaDelperiodePrivatBilDto(
                                fom = fom,
                                tom = tom,
                                reisedagerPerUke = 5,
                                bompengerPerDag = BigDecimal("50"),
                                fergekostnadPerDag = null,
                                skalBehandlesManuelt = false,
                                begrunnelseManuellBehandling = "",
                            ),
                        ),
                    aktivitetId = aktivitet.globalId,
                    aktivitetType = aktivitet.type.toString(),
                    adresse = "Tiltaksveien 1",
                ),
        )
    }

    private fun lagrePiggdekkDto(
        privatBilVilkårGlobalId: VilkårGlobalId,
        fom: LocalDate,
        tom: LocalDate,
        beløp: BigDecimal?,
        svarId: SvarId = SvarId.JA,
        vurderingBilligsteOblat: String = "Sesongoblat er billigst",
        typeOblat: TypeOblat = TypeOblat.SESONGOBLAT,
        begrunnelse: String = "Nødvendig utgift knyttet til vinterkjøring",
    ) = LagreVilkårDagligReisePiggdekkDto(
        fom = fom,
        tom = tom,
        svar =
            mapOf(
                RegelId.HAR_NØDVENDIGE_UTGIFTER_TIL_PIGGDEKKAVGIFT to
                    SvarOgBegrunnelseDto(
                        svar = svarId,
                        begrunnelse = begrunnelse,
                    ),
            ),
        fakta =
            beløp?.let {
                FaktaDagligReisePiggdekkDto(
                    vurderingBilligsteOblat = vurderingBilligsteOblat,
                    typeOblat = typeOblat,
                    beløp = it,
                )
            },
        privatBilVilkårGlobalId = privatBilVilkårGlobalId,
    )
}
