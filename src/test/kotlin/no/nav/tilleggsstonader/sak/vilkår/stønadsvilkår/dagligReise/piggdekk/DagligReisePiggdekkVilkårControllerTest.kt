package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.integrasjonstest.Testklient
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectProblemDetail
import no.nav.tilleggsstonader.sak.integrasjonstest.opprettBehandlingOgGjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.util.dummyReiseId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReisePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDelperiodePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.LagreVilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.FaktaDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.LagreVilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.SlettVilkårRequestDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.TypeOblat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.SvarOgBegrunnelseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelId
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.SvarId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.time.LocalDate

class DagligReisePiggdekkVilkårControllerTest : CleanDatabaseIntegrationTest() {
    @Test
    fun `skal kunne lagre, oppdatere og slette piggdekkvilkår`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val aktivitetId = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)

        val nyttVilkår = lagrePiggdekkDto(aktivitetId, fom = 10 januar 2026, tom = 20 januar 2026, beløp = BigDecimal("900"))

        val opprettet = kall.vilkårDagligReisePiggdekk.opprettVilkår(behandlingContext.behandlingId, nyttVilkår)
        assertThat(opprettet.fakta.aktivitetId).isEqualTo(aktivitetId)
        assertThat(opprettet.fakta.aktivitetType).isEqualTo("TILTAK")
        assertThat(opprettet.fakta.typeOblat).isEqualTo(TypeOblat.SESONGOBLAT)
        assertThat(opprettet.fakta.beløp).isEqualByComparingTo(BigDecimal("900"))

        val oppdatertDto =
            nyttVilkår.copy(
                fakta =
                    nyttVilkår.fakta.copy(
                        typeOblat = TypeOblat.MÅNEDSOBLAT,
                        beløp = BigDecimal("1200"),
                    ),
            )
        val oppdatert = kall.vilkårDagligReisePiggdekk.oppdaterVilkår(oppdatertDto, opprettet.id, behandlingContext.behandlingId)
        assertThat(oppdatert.fakta.typeOblat).isEqualTo(TypeOblat.MÅNEDSOBLAT)
        assertThat(oppdatert.fakta.beløp).isEqualByComparingTo(BigDecimal("1200"))
        val gjenlest = kall.vilkårDagligReisePiggdekk.hentVilkår(behandlingContext.behandlingId).single()
        assertThat(gjenlest.fakta.aktivitetId).isEqualTo(aktivitetId)
        assertThat(gjenlest.fakta.aktivitetType).isEqualTo(opprettet.fakta.aktivitetType)

        val slettet =
            kall.vilkårDagligReisePiggdekk.slettVilkår(
                behandlingId = behandlingContext.behandlingId,
                vilkårId = oppdatert.id,
                dto = SlettVilkårRequestDto(),
            )
        assertThat(slettet.slettetPermanent).isTrue
        assertThat(slettet.vilkår.fakta.aktivitetId).isEqualTo(aktivitetId)
        assertThat(kall.vilkårDagligReisePiggdekk.hentVilkår(behandlingContext.behandlingId)).isEmpty()
    }

    @Test
    fun `skal avvise piggdekkvilkår uten aktivitetsvalg`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val aktivitetId = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)
        val gyldigVilkår = lagrePiggdekkDto(aktivitetId, fom, tom, BigDecimal("900"))
        val forespørselUtenAktivitet =
            mapOf(
                "fom" to fom.toString(),
                "tom" to tom.toString(),
                "svar" to gyldigVilkår.svar,
                "fakta" to
                    mapOf(
                        "typeOblat" to gyldigVilkår.fakta.typeOblat,
                        "beløp" to gyldigVilkår.fakta.beløp,
                        "vurderingBilligsteOblat" to gyldigVilkår.fakta.vurderingBilligsteOblat,
                        "begrunnelse" to gyldigVilkår.fakta.begrunnelse,
                    ),
            )

        Testklient(this)
            .post("/api/vilkar/daglig-reise/piggdekk/${behandlingContext.behandlingId}", forespørselUtenAktivitet)
            .expectStatus()
            .isBadRequest
    }

    @Test
    fun `skal feile når piggdekkperiode ligger utenfor privatbil-periode`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val aktivitetId = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)

        val utenforPeriode = lagrePiggdekkDto(aktivitetId, fom = 1 januar 2027, tom = 31 januar 2027, beløp = BigDecimal("500"))

        kall.vilkårDagligReisePiggdekk.apiRespons
            .opprettVilkår(behandlingContext.behandlingId, utenforPeriode)
            .expectProblemDetail(
                forventetStatus = HttpStatus.BAD_REQUEST,
                forventetDetail = "Perioden for piggdekkavgift må være innenfor en privatbilperiode for den valgte aktiviteten",
            )
    }

    @Test
    fun `skal kunne lagre piggdekkvilkår med nei-svar uten oblatfelter`() {
        val fom = 1 januar 2026
        val tom = 31 januar 2026
        val behandlingContext = opprettDagligReiseBehandling(fom, tom)
        val aktivitetId = opprettPrivatBilVilkår(behandlingContext.behandlingId, fom, tom)

        val nyttVilkår =
            lagrePiggdekkDto(
                aktivitetId = aktivitetId,
                fom = 10 januar 2026,
                tom = 20 januar 2026,
                beløp = null,
                svarId = SvarId.NEI,
                vurderingBilligsteOblat = "",
                typeOblat = null,
                begrunnelse = "Ikke nødvendig utgift",
            )

        val opprettet = kall.vilkårDagligReisePiggdekk.opprettVilkår(behandlingContext.behandlingId, nyttVilkår)

        assertThat(opprettet.resultat).isEqualTo(Vilkårsresultat.IKKE_OPPFYLT)
        assertThat(opprettet.fakta.typeOblat).isNull()
        assertThat(opprettet.fakta.beløp).isNull()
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
    ): VilkårperiodeGlobalId {
        val aktivitet =
            kall.vilkårperiode
                .hentForBehandling(behandlingId)
                .vilkårperioder
                .aktiviteter
                .single()

        kall.vilkårDagligReise.opprettVilkår(
            behandlingId = behandlingId,
            dto =
                LagreVilkårDagligReiseDto(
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
                ),
        )
        return aktivitet.globalId
    }

    private fun lagrePiggdekkDto(
        aktivitetId: VilkårperiodeGlobalId,
        fom: LocalDate,
        tom: LocalDate,
        beløp: BigDecimal?,
        svarId: SvarId = SvarId.JA,
        vurderingBilligsteOblat: String = "Sesongoblat er billigst",
        typeOblat: TypeOblat? = TypeOblat.SESONGOBLAT,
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
            FaktaDagligReisePiggdekkDto(
                aktivitetId = aktivitetId,
                vurderingBilligsteOblat = vurderingBilligsteOblat,
                typeOblat = typeOblat,
                beløp = beløp,
                begrunnelse = begrunnelse,
            ),
    )
}
