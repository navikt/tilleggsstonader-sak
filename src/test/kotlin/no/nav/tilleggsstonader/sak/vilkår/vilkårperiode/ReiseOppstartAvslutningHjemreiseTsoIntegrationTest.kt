package no.nav.tilleggsstonader.sak.vilkår.vilkårperiode

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.februar
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.fagsak.domain.PersonIdent
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectOkWithBody
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.opprettOgTilordneOppgaveForBehandling
import no.nav.tilleggsstonader.sak.integrasjonstest.gjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.Satstype
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TilkjentYtelseRepository
import no.nav.tilleggsstonader.sak.utbetaling.tilkjentytelse.domain.TypeAndel
import no.nav.tilleggsstonader.sak.util.behandling
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.domain.Transportmiddel
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.InnvilgelseReiseOppstartAvslutningHjemreiseResponse
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.Vilkårsresultat
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.VilkårROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.MålgruppeType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.math.BigDecimal
import java.time.LocalDate

class ReiseOppstartAvslutningHjemreiseTsoIntegrationTest : CleanDatabaseIntegrationTest() {
    val ident = "12345678910"

    @Autowired
    lateinit var tilkjentYtelseRepository: TilkjentYtelseRepository

    @Test
    fun `skal kunne lagre stønadsvilkår, beregne ytelse og opprette andel tilkjent ytelse for reise oppstart TSO`() {
        val reisedato = 1 januar 2026 // torsdag

        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(
                behandling = behandling(),
                stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                identer = setOf(PersonIdent(ident = ident)),
            )

        opprettOgTilordneOppgaveForBehandling(behandling.id)

        gjennomførBehandlingsløp(ident = ident, behandlingId = behandling.id, tilSteg = StegType.SIMULERING) {
            aktivitet {
                opprett {
                    aktivitetTiltakTsoReiseTilOppstart(reisedato, reisedato)
                }
            }
            målgruppe {
                opprett {
                    målgruppeAAP(reisedato, reisedato)
                }
            }
            vilkår {
                opprett {
                    paraplyvilkår(
                        fom = reisedato,
                        tom = reisedato,
                        antallHjemreiser = 4,
                        antallHjemreiserKommentar = "kommentar",
                    ) {
                        offentligTransportReiseOppstartAvslutningHjemreise(fom = reisedato)
                    }
                }
            }
        }

        val vilkårperioder = kall.vilkårperiode.hentForBehandling(behandling.id).vilkårperioder

        assertThat(vilkårperioder.målgrupper).hasSize(1)
        assertThat(vilkårperioder.aktiviteter).hasSize(1)

        val målgruppe = vilkårperioder.målgrupper.single()
        assertThat(målgruppe.type).isEqualTo(MålgruppeType.AAP)

        val aktivitet = vilkårperioder.aktiviteter.single()
        assertThat(aktivitet.type).isEqualTo(AktivitetType.TILTAK)

        val vilkår = kall.vilkårReiseOppstartAvslutningHjemreise.hentVilkår(behandling.id)
        assertThat(vilkår).hasSize(1)

        val aktivitetMedReiser = vilkår.single()
        assertThat(aktivitetMedReiser.aktivitetId).isEqualTo(aktivitet.globalId)
        assertThat(aktivitetMedReiser.aktivitetType).isEqualTo(AktivitetType.TILTAK)
        val paraply = aktivitetMedReiser.paraplyvilkår.single()
        assertThat(paraply.reiser).hasSize(1)

        val reiseVilkår = paraply.reiser.single()
        assertThat(reiseVilkår.resultat).isEqualTo(Vilkårsresultat.OPPFYLT)
        assertThat(reiseVilkår.fakta.typeReiseformål).isEqualTo(TypeReiseformål.OPPSTART)
        assertThat(reiseVilkår.fakta).isInstanceOf(FaktaROAHOffentligTransportDto::class.java)
        assertThat(paraply.aktivitetId).isEqualTo(aktivitet.globalId)

        val vedtak =
            kall.vedtak.apiRespons
                .hentVedtak(Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO, behandling.id)
                .expectOkWithBody<InnvilgelseReiseOppstartAvslutningHjemreiseResponse>()

        val perioder = vedtak.beregningsresultat.perioder
        assertThat(perioder).hasSize(1)
        val reiser = perioder.single().reiser
        assertThat(reiser).hasSize(1)
        val reise = reiser.single()
        assertThat(reise.grunnlag.transportmiddel).isEqualTo(Transportmiddel.OFFENTLIG_TRANSPORT)
        assertThat(reise.beløp).isEqualByComparingTo(BigDecimal(40))
        assertThat(reise.grunnlag.fom).isEqualTo(reisedato)
        assertThat(reise.grunnlag.tom).isEqualTo(reisedato)

        val tilkjentYtelse = tilkjentYtelseRepository.findByBehandlingId(behandling.id)
        assertThat(tilkjentYtelse).isNotNull
        assertThat(tilkjentYtelse!!.andelerTilkjentYtelse).hasSize(1)

        val andel = tilkjentYtelse.andelerTilkjentYtelse.single()
        assertThat(andel.type).isEqualTo(TypeAndel.REISE_OPPSTART_AAP)
        assertThat(andel.satstype).isEqualTo(Satstype.DAG)
        assertThat(andel.fom).isEqualTo(reisedato)
        assertThat(andel.tom).isEqualTo(reisedato)
        assertThat(andel.beløp).isEqualTo(40)
    }

    @Test
    fun `skal kunne fullføre flyten for alle type reiseformål`() {
        val fom = 1 januar 2026
        val hjemreiseFom = 2 januar 2026
        val hjemreiseTom = 3 januar 2026
        val tom = 31 mars 2026

        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(
                behandling = behandling(),
                stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                identer = setOf(PersonIdent(ident = ident)),
            )

        opprettOgTilordneOppgaveForBehandling(behandling.id)

        gjennomførBehandlingsløp(ident = ident, behandlingId = behandling.id, tilSteg = StegType.SIMULERING) {
            defaultROAHTSOTestdata(fom, tom)
        }

        val vilkår = kall.vilkårReiseOppstartAvslutningHjemreise.hentVilkår(behandling.id)
        assertThat(vilkår).hasSize(1)
        val paraplyer = vilkår.single().paraplyvilkår
        assertThat(paraplyer).hasSize(1)
        val reiser = paraplyer.single().reiser
        assertThat(reiser).hasSize(3)

        validerVilkår(
            lagretVilkår = reiser[0],
            forventetType = TypeReiseformål.OPPSTART,
            forventetFom = fom,
            forventetTom = fom,
        )

        validerVilkår(
            lagretVilkår = reiser[1],
            forventetType = TypeReiseformål.HJEMREISE,
            forventetFom = hjemreiseFom,
            forventetTom = hjemreiseTom,
        )

        validerVilkår(
            lagretVilkår = reiser[2],
            forventetType = TypeReiseformål.AVSLUTNING,
            forventetFom = tom,
            forventetTom = tom,
        )
    }

    @Test
    fun `skal knytte reiser til riktig paraplyvilkår når behandlingen har flere paraplyvilkår`() {
        val fom = 1 januar 2026
        val hjemreiseFom = 1 februar 2026
        val hjemreiseTom = 2 februar 2026
        val paraplyToFom = 1 mars 2026
        val tom = 31 mars 2026

        val behandling =
            testoppsettService.opprettBehandlingMedFagsak(
                behandling = behandling(),
                stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                identer = setOf(PersonIdent(ident = ident)),
            )

        opprettOgTilordneOppgaveForBehandling(behandling.id)

        gjennomførBehandlingsløp(ident = ident, behandlingId = behandling.id, tilSteg = StegType.SIMULERING) {
            aktivitet {
                opprett {
                    aktivitetTiltakTsoReiseTilOppstart(fom, tom)
                }
            }
            målgruppe {
                opprett {
                    målgruppeAAP(fom, tom)
                }
            }
            vilkår {
                opprett {
                    paraplyvilkår(
                        fom = fom,
                        tom = 28 februar 2026,
                        antallHjemreiser = 4,
                        antallHjemreiserKommentar = "kommentar for første periode",
                    ) {
                        offentligTransportReiseOppstartAvslutningHjemreise(
                            fom = fom,
                            typeReiseformål = TypeReiseformål.OPPSTART,
                        )
                        offentligTransportReiseOppstartAvslutningHjemreise(
                            fom = hjemreiseFom,
                            tom = hjemreiseTom,
                            typeReiseformål = TypeReiseformål.HJEMREISE,
                        )
                    }
                    paraplyvilkår(
                        fom = paraplyToFom,
                        tom = tom,
                        antallHjemreiser = 4,
                        antallHjemreiserKommentar = "kommentar for andre periode",
                    ) {
                        offentligTransportReiseOppstartAvslutningHjemreise(
                            fom = tom,
                            typeReiseformål = TypeReiseformål.AVSLUTNING,
                        )
                    }
                }
            }
        }

        val aktivitetMedReiser = kall.vilkårReiseOppstartAvslutningHjemreise.hentVilkår(behandling.id).single()
        val paraplyer = aktivitetMedReiser.paraplyvilkår
        assertThat(paraplyer).hasSize(2)
        assertThat(paraplyer.flatMap { it.reiser }).hasSize(3)
        assertThat(paraplyer[0].reiser.map { it.fakta.typeReiseformål })
            .containsExactlyInAnyOrder(TypeReiseformål.OPPSTART, TypeReiseformål.HJEMREISE)
        assertThat(paraplyer[1].reiser.map { it.fakta.typeReiseformål })
            .containsExactly(TypeReiseformål.AVSLUTNING)
    }

    private fun validerVilkår(
        lagretVilkår: VilkårROAHReiseDto,
        forventetType: TypeReiseformål,
        forventetFom: LocalDate,
        forventetTom: LocalDate,
    ) {
        assertThat(lagretVilkår.fom).isEqualTo(forventetFom)
        assertThat(lagretVilkår.tom).isEqualTo(forventetTom)
        assertThat(lagretVilkår.fakta.typeReiseformål).isEqualTo(forventetType)
    }
}
