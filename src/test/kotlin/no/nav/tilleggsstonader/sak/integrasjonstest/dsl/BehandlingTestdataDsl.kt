package no.nav.tilleggsstonader.sak.integrasjonstest.dsl

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.libs.utils.dato.januar
import no.nav.tilleggsstonader.sak.util.tilFørsteDagIMåneden
import no.nav.tilleggsstonader.sak.util.toYearMonth
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDelperiodePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.TypeReiseformål
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeGlobalId
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.VilkårperiodeDto
import java.math.BigDecimal
import java.time.LocalDate

@BehandlingTestdataDslMarker
class BehandlingTestdataDsl internal constructor() {
    internal val aktivitet: VilkårperiodeTestdataDsl = VilkårperiodeTestdataDsl()
    internal val målgruppe: VilkårperiodeTestdataDsl = VilkårperiodeTestdataDsl()
    internal val vilkår: StønadsvilkårTestdataDsl = StønadsvilkårTestdataDsl()
    internal var vedtak: OpprettVedtakTestdataDsl = OpprettVedtakTestdataDsl()
    internal var kjørelisterTilInnsending: List<KjørelisteTestdataDsl> = mutableListOf()

    fun aktivitet(block: VilkårperiodeTestdataDsl.() -> Unit) {
        aktivitet.apply(block)
    }

    fun målgruppe(block: VilkårperiodeTestdataDsl.() -> Unit) {
        målgruppe.apply(block)
    }

    fun vilkår(block: StønadsvilkårTestdataDsl.() -> Unit) {
        vilkår.apply(block)
    }

    fun vedtak(block: OpprettVedtakTestdataDsl.() -> Unit) {
        vedtak.apply(block)
    }

    fun sendInnKjøreliste(block: KjørelisteTestdataDsl.() -> Unit) {
        kjørelisterTilInnsending += KjørelisteTestdataDsl().apply(block)
    }

    companion object {
        fun build(block: BehandlingTestdataDsl.() -> Unit): BehandlingTestdataDsl = BehandlingTestdataDsl().apply(block)

        fun utenData() = BehandlingTestdataDsl()
    }

    private val defaultFom = 1 januar 2026
    private val defaultTom = 31 januar 2026

    // Hjelpefunksjoner for å sette opp testdata f.eks. for en gitt stønadstype
    fun defaultDagligReiseTsoTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakTso(fom, tom)
            }
        }
        målgruppe {
            opprett {
                målgruppeAAP(fom, tom)
            }
        }
        vilkår {
            opprett {
                offentligTransport(fom = fom, tom = tom)
            }
        }
    }

    fun defaultDagligReisePrivatBilTsoTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
        totalReiseavstand: BigDecimal = 20.toBigDecimal(),
        delperioder: List<FaktaDelperiodePrivatBilDto> =
            listOf(
                FaktaDelperiodePrivatBilDto(
                    fom = fom,
                    tom = tom,
                    reisedagerPerUke = 5,
                    bompengerPerDag = null,
                    fergekostnadPerDag = null,
                    skalBehandlesManuelt = false,
                    begrunnelseManuellBehandling = null,
                ),
            ),
        hentAktivitetId: (List<VilkårperiodeDto>) -> VilkårperiodeGlobalId = { it.single().globalId },
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakTso(fom, tom)
            }
        }
        målgruppe {
            opprett {
                målgruppeAAP(fom, tom)
            }
        }
        vilkår {
            opprett {
                privatBil(
                    fom,
                    tom,
                    delperioder = delperioder,
                    hentAktivitetId = hentAktivitetId,
                    totalReiseavstand = totalReiseavstand,
                )
            }
        }
    }

    fun defaultDagligReisePrivatBilTsrTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
        totalReiseavstand: BigDecimal = 20.toBigDecimal(),
        delperioder: List<FaktaDelperiodePrivatBilDto> =
            listOf(
                FaktaDelperiodePrivatBilDto(
                    fom = fom,
                    tom = tom,
                    reisedagerPerUke = 5,
                    bompengerPerDag = null,
                    fergekostnadPerDag = null,
                    skalBehandlesManuelt = false,
                    begrunnelseManuellBehandling = null,
                ),
            ),
        hentAktivitetId: (List<VilkårperiodeDto>) -> VilkårperiodeGlobalId = { it.single().globalId },
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakTsr(fom, tom, tiltaksvariant = TypeAktivitet.GRUPPEAMO)
            }
        }
        målgruppe {
            opprett {
                målgruppeTiltakspenger(fom, tom)
            }
        }
        vilkår {
            opprett {
                privatBil(
                    fom,
                    tom,
                    delperioder = delperioder,
                    hentAktivitetId = hentAktivitetId,
                    totalReiseavstand = totalReiseavstand,
                )
            }
        }
    }

    fun defaultDagligReiseTsrTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakTsr(
                    fom = fom,
                    tom = tom,
                    tiltaksvariant = TypeAktivitet.GRUPPEAMO,
                )
            }
        }
        målgruppe {
            opprett {
                målgruppeTiltakspenger(fom, tom)
            }
        }
        vilkår {
            opprett {
                offentligTransport(fom = fom, tom = tom)
            }
        }
    }

    fun defaultPassAvBarnTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakPassAvBarn(
                    fom = fom,
                    tom = tom,
                    aktivitetsdager = 4,
                )
            }
        }
        målgruppe {
            opprett {
                målgruppeAAP(fom, tom)
            }
        }
        vilkår {
            opprett {
                passBarn(
                    fom = fom.toYearMonth(),
                    tom = tom.toYearMonth(),
                    utgift = 1000,
                )
            }
        }
    }

    fun defaultLæremidlerTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
    ) {
        aktivitet {
            opprett {
                aktivitetUtdanningLæremidler(fom, tom)
            }
        }
        målgruppe {
            opprett {
                målgruppeAAP(fom, tom)
            }
        }
    }

    fun defaultBoutgifterTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakBoutgifter(fom, tom)
            }
        }
        målgruppe {
            opprett {
                målgruppeAAP(fom, tom)
            }
        }
        vilkår {
            opprett {
                løpendeutgifterEnBolig(fom.tilFørsteDagIMåneden(), tom)
            }
        }
    }

    /**
     * Testdata for reise til samling gjelder tema **TSO**.
     * Bruker målgruppe AAP, som ruter journalposten/behandlingen til TSO,
     * jf. `MålgruppeType.kanBrukesForStønad`.
     */
    fun defaultReiseTilSamlingTSOTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakTsoReiseTilSamling(fom, tom)
            }
        }
        målgruppe {
            opprett {
                målgruppeAAP(fom, tom)
            }
        }
        vilkår {
            opprett {
                offentligTransportReiseTilSamling(fom, tom)
            }
        }
    }

    /**
     * Testdata for reise til samling gjelder tema **TSR**.
     * Bruker målgruppe TILTAKSPENGER, som ruter journalposten/behandlingen til TSR,
     * jf. `MålgruppeType.kanBrukesForStønad`.
     */
    fun defaultReiseTilSamlingTSRTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
    ) {
        aktivitet {
            opprett {
                aktivitetTiltakTsrReiseTilSamling(fom, tom)
            }
        }
        målgruppe {
            opprett {
                målgruppeTiltakspenger(fom, tom)
            }
        }
        vilkår {
            opprett {
                offentligTransportReiseTilSamling(fom, tom, hentAktivitet = { it.single() })
            }
        }
    }

    fun defaultROAHTSOTestdata(
        fom: LocalDate = defaultFom,
        tom: LocalDate = defaultTom,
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
                    fom = fom,
                    tom = tom,
                    antallHjemreiser = 4,
                    antallHjemreiserKommentar = "kommentar",
                ) {
                    offentligTransportReiseOppstartAvslutningHjemreise(
                        fom = fom,
                        typeReiseformål = TypeReiseformål.OPPSTART,
                    )
                    offentligTransportReiseOppstartAvslutningHjemreise(
                        fom = fom.plusDays(1).coerceAtMost(tom),
                        tom = fom.plusDays(2).coerceAtMost(tom),
                        typeReiseformål = TypeReiseformål.HJEMREISE,
                    )
                    offentligTransportReiseOppstartAvslutningHjemreise(
                        fom = tom,
                        typeReiseformål = TypeReiseformål.AVSLUTNING,
                    )
                }
            }
        }
    }
}
