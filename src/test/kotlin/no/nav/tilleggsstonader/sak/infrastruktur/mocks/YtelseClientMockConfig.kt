package no.nav.tilleggsstonader.sak.infrastruktur.mocks

import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import no.nav.tilleggsstonader.kontrakter.ytelse.EnsligForsørgerStønadstype
import no.nav.tilleggsstonader.kontrakter.ytelse.GjenståendeDagerFraTelleverk
import no.nav.tilleggsstonader.kontrakter.ytelse.ResultatKilde
import no.nav.tilleggsstonader.kontrakter.ytelse.TypeYtelsePeriode
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePeriode
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePerioderDto.KildeResultatYtelse
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePerioderRequest
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelseClient
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelsePerioderUtil.ytelsePerioderDto
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.context.annotation.Profile
import java.time.LocalDate

@Configuration
@Profile("mock-ytelse-client")
class YtelseClientMockConfig {
    @Bean
    @Primary
    fun ytelseClient() = mockk<YtelseClient>().apply { resetTilDefault(this) }

    companion object {
        fun resetTilDefault(client: YtelseClient) {
            clearMocks(client)
            every { client.hentYtelser(any()) } answers {
                val request = firstArg<YtelsePerioderRequest>()

                val iDag = LocalDate.now()
                val omEnMåned = iDag.plusMonths(1)

                val perioder =
                    request.typer
                        .mapNotNull { type ->
                            when (type) {
                                TypeYtelsePeriode.DAGPENGER ->
                                    YtelsePeriode.Dagpenger(
                                        fom = iDag,
                                        tom = null,
                                        gjenståendeDagerFraTelleverk =
                                            GjenståendeDagerFraTelleverk(
                                                dato = iDag,
                                                antallDager = 40,
                                            ),
                                    )
                                TypeYtelsePeriode.ENSLIG_FORSØRGER ->
                                    YtelsePeriode.EnsligForsørger(
                                        fom = iDag,
                                        tom = omEnMåned,
                                        ensligForsørgerStønadstype = EnsligForsørgerStønadstype.OVERGANGSSTØNAD,
                                        erNyttRegelverk2026 = false,
                                    )
                                TypeYtelsePeriode.AAP ->
                                    YtelsePeriode.AAP(
                                        fom = iDag,
                                        tom = omEnMåned,
                                        aapErFerdigAvklart = false,
                                    )
                                TypeYtelsePeriode.OMSTILLINGSSTØNAD ->
                                    YtelsePeriode.Omstillingsstønad(
                                        fom = iDag,
                                        tom = omEnMåned,
                                    )
                                TypeYtelsePeriode.TILTAKSPENGER_TPSAK ->
                                    YtelsePeriode.TiltakspengerTPSak(
                                        fom = iDag,
                                        tom = omEnMåned,
                                    )
                                TypeYtelsePeriode.TILTAKSPENGER_ARENA ->
                                    YtelsePeriode.TiltakspengerArena(
                                        fom = iDag,
                                        tom = omEnMåned,
                                    )
                                TypeYtelsePeriode.AKTIVITETSPENGER ->
                                    YtelsePeriode.Aktivitetspenger(
                                        fom = iDag,
                                        tom = omEnMåned,
                                    )
                                TypeYtelsePeriode.ARBEIDSSØKER ->
                                    YtelsePeriode.Arbeidssøker(
                                        fom = iDag,
                                        tom = omEnMåned,
                                    )
                            }
                        }.toMutableList()
                if (request.typer.contains(TypeYtelsePeriode.AAP)) {
                    perioder +=
                        YtelsePeriode.AAP(
                            fom = iDag.plusDays(1),
                            tom = omEnMåned.plusDays(1),
                            aapErFerdigAvklart = true,
                        )
                }
                val kildeResultat =
                    request.typer.map {
                        KildeResultatYtelse(type = it, resultat = ResultatKilde.OK)
                    }
                ytelsePerioderDto(perioder = perioder, kildeResultat = kildeResultat)
            }
        }
    }
}
