package no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.beregning

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.libs.utils.dato.mars
import no.nav.tilleggsstonader.sak.CleanDatabaseIntegrationTest
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.FaktiskMålgruppe
import no.nav.tilleggsstonader.sak.integrasjonstest.extensions.kall.expectOkWithBody
import no.nav.tilleggsstonader.sak.integrasjonstest.opprettBehandlingOgGjennomførBehandlingsløp
import no.nav.tilleggsstonader.sak.vedtak.dto.VedtaksperiodeDto
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.InnvilgelseReiseOppstartAvslutningHjemreiseResponse
import no.nav.tilleggsstonader.sak.vedtak.reiseOppstartAvslutningHjemreise.dto.InnvilgelseReiseOppstartAvslutningHjemreiseTsoRequest
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårRepository
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.ROAHTestUtil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class ROAHBeregningIntegrationTest : CleanDatabaseIntegrationTest() {
    val ident = "12345678910"

    @Autowired
    private lateinit var vilkårRepository: VilkårRepository

    @Test
    fun `skal kun beregne og innvilge oppfylte reiser innenfor oppfylte perioder med midlertidig bosted`() {
        val fom = 1 januar 2026
        val tom = 31 mars 2026

        // TODO: Endre testdata til å ha overlappende perioder for å faktisk sjekke at det fjernes når det blir lov
        val behandlingContext =
            opprettBehandlingOgGjennomførBehandlingsløp(
                stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                tilSteg = StegType.BEREGNE_YTELSE,
            ) {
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
                            fom,
                            31 januar 2026,
                            antallHjemreiser = 4,
                            svar = ROAHTestUtil.ikkeOppfylteSvarMidlertidigBostedDto(),
                        ) {
                            offentligTransportReiseOppstartAvslutningHjemreise(
                                fom = fom,
                                tom = fom,
                                typeReiseformål = TypeReiseformål.OPPSTART,
                            )
                        }
                        paraplyvilkår(
                            1 mars 2026,
                            tom,
                            antallHjemreiser = 4,
                            svar = ROAHTestUtil.oppfylteSvarMidlertidigBostedDto(),
                        ) {
                            offentligTransportReiseOppstartAvslutningHjemreise(
                                fom = tom,
                                tom = tom,
                                typeReiseformål = TypeReiseformål.AVSLUTNING,
                            )
                        }
                    }
                }
            }

        /*
        TODO: Oppdater denne testen til å fullføre hele behandlingsløpet fremfor å kalle innvilgelse selv.
        Avhenger av å fikse "foreslå vedtaksperioder når parent er ikke_oppfylt og child er oppfylt.
         */
        kall.vedtak.lagreInnvilgelse(
            stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
            behandlingId = behandlingContext.behandlingId,
            innvilgelseDto =
                InnvilgelseReiseOppstartAvslutningHjemreiseTsoRequest(
                    vedtaksperioder =
                        listOf(
                            VedtaksperiodeDto(
                                fom = tom,
                                tom = tom,
                                målgruppeType = FaktiskMålgruppe.NEDSATT_ARBEIDSEVNE,
                                aktivitetType = AktivitetType.TILTAK,
                            ),
                        ),
                ),
        )

        val vedtak =
            kall.vedtak
                .hentVedtak(
                    stønadstype = Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
                    behandlingId = behandlingContext.behandlingId,
                ).expectOkWithBody<InnvilgelseReiseOppstartAvslutningHjemreiseResponse>()

        assertThat(vedtak.beregningsresultat.perioder).hasSize(1)

        with(vedtak.beregningsresultat.perioder.single()) {
            assertThat(this.fom).isEqualTo(1 mars 2026)
            assertThat(this.tom).isEqualTo(tom)
            assertThat(reiser).hasSize(1)
            assertThat(reiser[0].grunnlag.tom).isEqualTo(tom)
        }
    }
}
