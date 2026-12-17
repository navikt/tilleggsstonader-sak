package no.nav.tilleggsstonader.sak.behandling.fakta

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.søknad.JaNei
import no.nav.tilleggsstonader.libs.utils.fnr.Fødselsnummer
import no.nav.tilleggsstonader.sak.behandling.barn.BarnService
import no.nav.tilleggsstonader.sak.behandling.barn.BehandlingBarn
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.FaktaGrunnlagService
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.GeneriskFaktaGrunnlag
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.Grunnlag
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.BarnetilsynEF
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagAnnenForelderSaksinformasjon
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagBarnAndreForeldreSaksinformasjon
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.GrunnlagBarn
import no.nav.tilleggsstonader.sak.opplysninger.søknad.SøknadService
import no.nav.tilleggsstonader.sak.opplysninger.søknad.boutgifter.DokumentasjonBoutgifter
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.AktivitetDagligReiseAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.DokumentasjonDagligReise
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.ReiseAdresse
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.TypeUtdanning
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.Adresse
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.AktivitetAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.HovedytelseAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.SøknadBarn
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.SøknadPassAvBarn
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.UtdanningAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.flytting.FlyttingDetaljer
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.AktivitetReiseTilSamlingAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.Avreiseadresse
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.DrosjeInfo
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.OffentligTransportInfo
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.PrivatBilInfo
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.Reisemåte
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.Samling
import no.nav.tilleggsstonader.sak.opplysninger.søknad.reiseTilSamling.UnntakFraOffentligTransport
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.ROAHAdresseAvsnitt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.roah.ROAHBarnOgSærligeBehovAvsnitt
import no.nav.tilleggsstonader.sak.util.antallÅrSiden
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.PassBarnRegelUtil.harFullførtFjerdetrinn
import org.springframework.stereotype.Service
import java.time.LocalDate
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.DekkesUtgiftenAvAndre as DekkesUtgiftenAvAndreKontrakt
import no.nav.tilleggsstonader.sak.opplysninger.søknad.dagligReise.Reise as ReiseDagligReise
import no.nav.tilleggsstonader.sak.opplysninger.søknad.domain.Dokumentasjon as SøknadDokumentasjon

/**
 * Denne klassen håndterer henting av VilkårGrunnlagDto
 */
@Service
class BehandlingFaktaService(
    private val søknadService: SøknadService,
    private val barnService: BarnService,
    private val faktaArbeidOgOppholdMapper: FaktaArbeidOgOppholdMapper,
    private val fagsakService: FagsakService,
    private val faktaGrunnlagService: FaktaGrunnlagService,
) {
    fun hentFakta(behandlingId: BehandlingId): BehandlingFaktaDto {
        val stønadstype = fagsakService.hentFagsakForBehandling(behandlingId).stønadstype
        return when (stønadstype) {
            Stønadstype.BARNETILSYN -> hentFaktaDtoForPassAvBarn(behandlingId)
            Stønadstype.LÆREMIDLER -> hentFaktaDtoForLæremidler(behandlingId)
            Stønadstype.BOUTGIFTER -> hentFaktaDtoForBoutgifter(behandlingId)
            Stønadstype.DAGLIG_REISE_TSO -> hentFaktaDtoForDagligReise(behandlingId)
            Stønadstype.DAGLIG_REISE_TSR -> hentFaktaDtoForDagligReise(behandlingId)
            Stønadstype.REISE_TIL_SAMLING_TSO,
            Stønadstype.REISE_TIL_SAMLING_TSR,
            -> hentFaktaDtoForReiseTilSamling(behandlingId)

            Stønadstype.FLYTTING_TSO,
            Stønadstype.FLYTTING_TSR,
            -> hentFaktaDtoForFlytting(behandlingId)

            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSO,
            Stønadstype.REISE_OPPSTART_AVSLUTNING_HJEMREISE_TSR,
            -> hentFaktaDtoForReiseOppstartAvslutningHjemreise(behandlingId)
            Stønadstype.REISE_ARBEID -> hentFaktaDtoForReiseArbeid(behandlingId)
        }
    }

    fun hentFaktaDtoForPassAvBarn(behandlingId: BehandlingId): BehandlingFaktaPassAvBarnDto {
        val søknad = søknadService.hentSøknadPassAvBarn(behandlingId)
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        return BehandlingFaktaPassAvBarnDto(
            søknadMottattTidspunkt = søknad?.mottattTidspunkt,
            hovedytelse = søknad?.data?.hovedytelse.let { mapHovedytelse(it) },
            aktivitet = mapAktivitet(søknad?.data?.aktivitet),
            barn = mapBarn(grunnlagsdata, søknad, behandlingId),
            dokumentasjon = søknad?.let { mapDokumentasjon(it.data.dokumentasjon, it.journalpostId, grunnlagsdata) },
            arena = arenaFakta(grunnlagsdata),
        )
    }

    fun hentFaktaDtoForLæremidler(behandlingId: BehandlingId): BehandlingFaktaLæremidlerDto {
        val søknad = søknadService.hentSøknadLæremidler(behandlingId)
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        val fødselsdato = grunnlagsdata.personopplysninger.fødsel?.fødselsdatoEller1JanForFødselsår()
        return BehandlingFaktaLæremidlerDto(
            søknadMottattTidspunkt = søknad?.mottattTidspunkt,
            hovedytelse = søknad?.data?.hovedytelse.let { mapHovedytelse(it) },
            dokumentasjon = søknad?.let { mapDokumentasjon(it.data.dokumentasjon, it.journalpostId, grunnlagsdata) },
            arena = arenaFakta(grunnlagsdata),
            utdanning = søknad?.data?.utdanning.let { mapUtdanning(it) },
            alder = antallÅrSiden(fødselsdato),
        )
    }

    private fun hentFaktaDtoForBoutgifter(behandlingId: BehandlingId): BehandlingFaktaBoutgifterDto {
        val søknad = søknadService.hentSøknadBoutgifter(behandlingId)
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        return BehandlingFaktaBoutgifterDto(
            søknadMottattTidspunkt = søknad?.mottattTidspunkt,
            hovedytelse = søknad?.data?.hovedytelse.let { mapHovedytelse(it) },
            aktiviteter = mapAktivitet(søknad?.data?.aktivitet),
            dokumentasjon = søknad?.let { mapDokumentasjon(it.data.dokumentasjon, it.journalpostId) },
            arena = arenaFakta(grunnlagsdata),
            boligEllerOvernatting =
                FaktaBoligEllerOvernatting(
                    søknadsgrunnlag = søknad?.data?.boutgifter?.tilFakta(),
                ),
            personopplysninger = mapPersonopplysninger(søknad?.data?.personopplysninger),
        )
    }

    private fun hentFaktaDtoForDagligReise(behandlingId: BehandlingId): BehandlingFaktaDagligReiseDto {
        val søknad = søknadService.hentSøknadDagligReise(behandlingId)
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        return BehandlingFaktaDagligReiseDto(
            søknadMottattTidspunkt = søknad?.mottattTidspunkt,
            hovedytelse = søknad?.data?.hovedytelse.let { mapHovedytelse(it) },
            dokumentasjon = søknad?.let { mapDokumentasjonDagligReise(it.data.dokumentasjon, it.journalpostId) },
            arena = arenaFakta(grunnlagsdata),
            aktiviteter = mapAktivitetForDagligReise(søknad?.data?.aktivitet),
            reiser = mapReise(søknad?.data?.reiser),
            personopplysninger = mapPersonopplysninger(søknad?.data?.personopplysninger),
        )
    }

    private fun hentFaktaDtoForReiseTilSamling(behandlingId: BehandlingId): BehandlingFaktaReiseTilSamlingDto {
        val søknad = søknadService.hentSøknadReiseTilSamling(behandlingId)
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        return BehandlingFaktaReiseTilSamlingDto(
            søknadMottattTidspunkt = søknad?.mottattTidspunkt,
            aktiviteter = mapAktivitetForReiseTilSamling(søknad?.data?.aktivitet),
            hovedytelse = søknad?.data?.hovedytelse.let { mapHovedytelse(it) },
            dokumentasjon = søknad?.let { mapDokumentasjon(it.data.dokumentasjon, it.journalpostId, grunnlagsdata) },
            arena = arenaFakta(grunnlagsdata),
            samlinger = mapSamlinger(søknad?.data?.samlinger),
            avreiseadresse = mapAvreiseadresse(søknad?.data?.avreiseadresse),
        )
    }

    private fun hentFaktaDtoForReiseOppstartAvslutningHjemreise(
        behandlingId: BehandlingId,
    ): BehandlingFaktaReiseOppstartAvslutningHjemreiseDto {
        val søknad = søknadService.hentSøknadROAH(behandlingId)
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        return BehandlingFaktaReiseOppstartAvslutningHjemreiseDto(
            søknadMottattTidspunkt = søknad?.mottattTidspunkt,
            hovedytelse = søknad?.let { mapHovedytelse(it.data.hovedytelse) },
            dokumentasjon = søknad?.let { mapDokumentasjon(it.data.dokumentasjon, it.journalpostId, grunnlagsdata) },
            arena = arenaFakta(grunnlagsdata),
            aktivitet = søknad?.let { mapAktivitet(it.data.aktivitet) },
            adresser = søknad?.data?.adresser?.let(::mapROAHAdresser),
            barnOgSærligeBehov = søknad?.data?.barnOgSærligeBehov?.let(::mapROAHBarnOgSærligeBehov),
            reiser =
                søknad?.data?.reiser?.map {
                    FaktaROAHReise(
                        typeReise = it.typeReise,
                        fom = it.fom,
                        tom = it.tom,
                        reisemåte = mapReisemåte(it.reisemåte),
                    )
                } ?: emptyList(),
        )
    }

    private fun mapROAHAdresser(adresser: ROAHAdresseAvsnitt) =
        FaktaROAHAdresser(
            måBoBorteHjemmefra = adresser.måBoBorteHjemmefra,
            periodeMidlertidigBosted =
                adresser.periodeMidlertidigBosted?.let {
                    FaktaROAHPeriodeMidlertidigBosted(
                        fomFlyttedato = it.fomFlyttedato,
                        tomFlyttedato = it.tomFlyttedato,
                    )
                },
            adresseOriginaltBosted =
                adresser.adresseOriginaltBosted?.let {
                    FaktaROAHOriginaltBosted(
                        skalReiseFraFolkeregistrertAdresse = it.skalReiseFraFolkeregistrertAdresse,
                        adresseOriginaltBosted = it.adresseOriginaltBosted?.let(::mapAdresse),
                    )
                },
            adresseMidlertidigBosted = adresser.adresseMidlertidigBosted?.let(::mapAdresse),
        )

    private fun mapAdresse(adresse: Adresse) =
        FaktaAdresse(
            gateadresse = adresse.adresse,
            postnummer = adresse.postnummer,
            poststed = adresse.poststed,
            landkode = adresse.landkode,
        )

    private fun mapROAHBarnOgSærligeBehov(barnOgSærligeBehov: ROAHBarnOgSærligeBehovAvsnitt) =
        FaktaROAHBarnOgSærligeBehov(
            harBarnUnder18SomHarFlyttetMed = barnOgSærligeBehov.harBarnUnder18SomHarFlyttetMed,
            hvilkeBarnFlytterMed = barnOgSærligeBehov.hvilkeBarnFlytterMed,
            harBarnHjemmeUnder4Klasse = barnOgSærligeBehov.harBarnHjemmeUnder4Klasse,
            harSærligeBehovForFlereHjemreiser = barnOgSærligeBehov.harSærligeBehovForFlereHjemreiser,
        )

    private fun hentFaktaDtoForFlytting(behandlingId: BehandlingId): BehandlingFaktaFlyttingDto {
        val søknad = søknadService.hentSøknadFlytting(behandlingId)
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        return BehandlingFaktaFlyttingDto(
            søknadMottattTidspunkt = søknad?.mottattTidspunkt,
            hovedytelse = mapHovedytelse(søknad?.data?.hovedytelse),
            dokumentasjon =
                søknad?.let {
                    mapDokumentasjon(it.data.dokumentasjon, it.journalpostId, grunnlagsdata)
                },
            arena = arenaFakta(grunnlagsdata),
            flyttingDetaljer = søknad?.data?.flyttingDetaljer?.let { mapFlyttingDetaljer(it) },
            erRegistrertSomArbeidssøker = søknad?.data?.arbeidssøker?.erRegistrertSomArbeidssøker,
        )
    }

    private fun hentFaktaDtoForReiseArbeid(behandlingId: BehandlingId): BehandlingFaktaReiseArbeidDto {
        val grunnlagsdata = faktaGrunnlagService.hentGrunnlagsdata(behandlingId)
        return BehandlingFaktaReiseArbeidDto(arena = arenaFakta(grunnlagsdata))
    }

    private fun mapFlyttingDetaljer(detaljer: FlyttingDetaljer) =
        FaktaFlyttingDetaljer(
            årsak = detaljer.årsak,
            flyttedato = detaljer.flyttedato,
            adresse =
                detaljer.adresse.let {
                    FaktaAdresse(
                        gateadresse = it.adresse,
                        postnummer = it.postnummer,
                        poststed = it.poststed,
                        landkode = it.landkode,
                    )
                },
            flyttemåte = detaljer.flyttemåte,
            utgifterDekketPåAnnenMåte = detaljer.utgifterDekketPåAnnenMåte,
            skalFlytteFraFolkeregistrertAdresse = detaljer.skalFlytteFraFolkeregistrertAdresse,
            adresseDetSkalFlyttesFra =
                FaktaAdresse(
                    gateadresse = detaljer.adresseDetSkalFlyttesFra.adresse,
                    postnummer = detaljer.adresseDetSkalFlyttesFra.postnummer,
                    poststed = detaljer.adresseDetSkalFlyttesFra.poststed,
                    landkode = detaljer.adresseDetSkalFlyttesFra.landkode,
                ),
            utgifterEgenFlytting =
                detaljer.utgifterEgenFlytting?.let {
                    FaktaUtgifterEgenFlytting(
                        avstand = it.avstand,
                        drivstoffType = it.drivstoffType,
                        hengerleie = it.hengerleie,
                        leiebil = it.leiebil,
                        bom = it.bom,
                        parkering = it.parkering,
                        ferje = it.ferje,
                        annet = it.annet,
                    )
                },
            flyttetilbud = detaljer.flyttetilbud?.map { FaktaFlyttetilbud(navn = it.navn, beløp = it.beløp) },
        )

    private fun arenaFakta(grunnlagsdata: Grunnlag): ArenaFakta? =
        grunnlagsdata.arenaVedtak?.let {
            ArenaFakta(
                vedtakTom = it.vedtakTom,
            )
        }

    private fun mapAktivitet(aktivitet: AktivitetAvsnitt?) =
        FaktaAktivitet(
            søknadsgrunnlag =
                aktivitet?.let {
                    SøknadsgrunnlagAktivitet(
                        aktiviteter =
                            it.aktiviteter
                                ?.map { it.label },
                        annenAktivitet = it.annenAktivitet,
                        lønnetAktivitet = it.lønnetAktivitet,
                        dekkesUtgiftenAvAndre = null,
                    )
                },
        )

    private fun mapAktivitetForReiseTilSamling(aktivitet: AktivitetReiseTilSamlingAvsnitt?) =
        FaktaAktivitetReiseTilSamling(
            aktivitet =
                FaktaAktivitet(
                    søknadsgrunnlag =
                        aktivitet?.let { avsnitt ->
                            SøknadsgrunnlagAktivitet(
                                aktiviteter = avsnitt.aktiviteter?.map { it.label },
                                annenAktivitet = avsnitt.annenAktivitet,
                                lønnetAktivitet = avsnitt.lønnetAktivitet,
                                dekkesUtgiftenAvAndre = mapDekkesUtgiftenAvAndreForReiseTilSamling(avsnitt),
                            )
                        },
                ),
        )

    private fun mapDekkesUtgiftenAvAndreForReiseTilSamling(avsnitt: AktivitetReiseTilSamlingAvsnitt): DekkesUtgiftenAvAndre? {
        val tilleggsopplysninger = avsnitt.tilleggsopplysningerAnnenAktivitet
        if (tilleggsopplysninger == null && avsnitt.annenAktivitetTypeUtdanning == null) {
            return null
        }

        return DekkesUtgiftenAvAndre(
            typeUtdanning = avsnitt.annenAktivitetTypeUtdanning?.let { TypeUtdanning.valueOf(it.name) },
            lærling = tilleggsopplysninger?.erLærlingEllerLiknende,
            arbeidsgiverDekkerUtgift = tilleggsopplysninger?.fårDekketReise,
            erUnder25år = tilleggsopplysninger?.erUnder25År,
            betalerForReisenTilSkolenSelv = tilleggsopplysninger?.måBetaleForReiseTilSkole,
            lønnetAktivitet = avsnitt.lønnetAktivitet,
        )
    }

    private fun mapAktivitetForDagligReise(aktivitet: AktivitetDagligReiseAvsnitt?) =
        FaktaAktivitetDagligReise(
            aktivitet =
                FaktaAktivitet(
                    søknadsgrunnlag =
                        aktivitet?.let {
                            SøknadsgrunnlagAktivitet(
                                aktiviteter =
                                    it.aktiviteter
                                        ?.map { it.label },
                                annenAktivitet = it.annenAktivitet,
                                lønnetAktivitet = null,
                                dekkesUtgiftenAvAndre = mapDekkesUtgiftenAvAndre(it.dekkesUtgiftenAvAndre),
                            )
                        },
                ),
        )

    private fun mapDekkesUtgiftenAvAndre(dekkesUtgiftenAvAndre: DekkesUtgiftenAvAndreKontrakt?): DekkesUtgiftenAvAndre? {
        if (dekkesUtgiftenAvAndre === null) {
            return null
        }

        return DekkesUtgiftenAvAndre(
            typeUtdanning = dekkesUtgiftenAvAndre.typeUtdanning,
            lærling = dekkesUtgiftenAvAndre.lærling,
            arbeidsgiverDekkerUtgift = dekkesUtgiftenAvAndre.arbeidsgiverDekkerUtgift,
            erUnder25år = dekkesUtgiftenAvAndre.erUnder25år,
            betalerForReisenTilSkolenSelv = dekkesUtgiftenAvAndre.betalerForReisenTilSkolenSelv,
            lønnetAktivitet = dekkesUtgiftenAvAndre.lønnetAktivitet,
        )
    }

    private fun mapReise(reiser: List<ReiseDagligReise>?): List<FaktaReise>? =
        reiser?.map { reise ->
            FaktaReise(
                skalReiseFraFolkeregistrertAdresse = reise.skalReiseFraFolkeregistrertAdresse,
                adresseDetSkalReisesFra = reise.adresseDetSkalReisesFra,
                reiseAdresse = reise.adresse,
                periode = reise.periode,
                dagerPerUke = reise.dagerPerUke,
                harMerEnn6KmReisevei = reise.harMerEnn6KmReisevei,
                lengdeReisevei = reise.lengdeReisevei,
                harBehovForTransportUavhengigAvReisensLengde = reise.harBehovForTransportUavhengigAvReisensLengde,
                leveringOgHentingIBarnehage = reise.leveringOgHentingIBarnehage,
                kanReiseMedOffentligTransport = reise.kanReiseMedOffentligTransport,
                offentligTransport = reise.offentligTransport,
                privatTransport = reise.privatTransport,
            )
        }

    private fun mapSamlinger(samlinger: List<Samling>?): List<FaktaSamling> =
        samlinger?.map {
            FaktaSamling(
                fom = it.fom,
                tom = it.tom,
                erObligatorisk = it.erObligatorisk,
                adresse =
                    it.adresse.let { adresse ->
                        ReiseAdresse(
                            gateadresse = adresse.adresse,
                            postnummer = adresse.postnummer,
                            poststed = adresse.poststed,
                        )
                    },
                antallKilometerEnVei = it.antallKilometerEnVei,
                reisemåte = mapReisemåte(it.reisemåte),
            )
        } ?: emptyList()

    private fun mapAvreiseadresse(avreiseadresse: Avreiseadresse?): FaktaAvreiseadresse? =
        avreiseadresse?.let {
            FaktaAvreiseadresse(
                skalReiseFraFolkeregistrertAdresse = it.skalReiseFraFolkeregistrertAdresse,
                adresseDetSkalReisesFra =
                    it.adresseDetSkalReisesFra?.let { adresse ->
                        ReiseAdresse(
                            gateadresse = adresse.adresse,
                            postnummer = adresse.postnummer,
                            poststed = adresse.poststed,
                        )
                    },
            )
        }

    private fun mapReisemåte(reisemåte: Reisemåte?): FaktaReisemåte? =
        reisemåte?.let {
            FaktaReisemåte(
                hvilkeTransportmidlerBleBenyttet = it.hvilkeTransportmidlerBleBenyttet,
                unntakFraOffentligTransport =
                    mapUnntakFraOffentligTransport(
                        it.unntakFraOffentligTransport,
                    ),
                unntakFraPrivatBil = it.unntakFraPrivatBil,
                offentligTransport = mapOffentligTransport(it.offentligTransport),
                privatBil = mapPrivatBil(it.privatBil),
                drosje = mapDrosje(it.drosje),
            )
        }

    private fun mapUnntakFraOffentligTransport(unntak: UnntakFraOffentligTransport?): FaktaUnntakFraOffentligTransport? =
        unntak?.let {
            FaktaUnntakFraOffentligTransport(
                årsaker = it.årsaker,
                beskrivelseAvNødvendigUtstyr = it.beskrivelseAvNødvendigUtstyr,
                leveringOgHentingIBarnehage =
                    it.leveringOgHentingIBarnehage?.let { barnehage ->
                        FaktaLeveringOgHentingIBarnehage(
                            gateadresse = barnehage.gateadresse,
                            postnummer = barnehage.postnummer,
                        )
                    },
            )
        }

    private fun mapOffentligTransport(offentligTransport: OffentligTransportInfo?): FaktaOffentligTransportInfo? =
        offentligTransport?.let {
            FaktaOffentligTransportInfo(
                totalUtgifterOffentligTransport = it.totalUtgifterOffentligTransport,
            )
        }

    private fun mapPrivatBil(privatBil: PrivatBilInfo?): FaktaPrivatBilInfo? =
        privatBil?.let {
            FaktaPrivatBilInfo(
                benyttetEgenBil = it.benyttetEgenBil,
                betalteForReisen = it.betalteForReisen,
                infoBilKunDelerAvStrekning =
                    it.infoBilKunDelerAvStrekning?.let { info ->
                        FaktaInfoBilKunDelerAvStrekning(
                            strekningHvorBilBleBenyttet = info.strekningHvorBilBleBenyttet,
                            antallKilometerKjørt = info.antallKilometerKjørt,
                        )
                    },
                utgifterPrivatBil =
                    it.utgifterPrivatBil?.let { utgifter ->
                        FaktaUtgifterPrivatBil(
                            bompenger = utgifter.bompenger,
                            ferge = utgifter.ferge,
                            piggdekkavgift = utgifter.piggdekkavgift,
                            parkering = utgifter.parkering,
                            drivstoffType = utgifter.drivstoffType,
                        )
                    },
            )
        }

    private fun mapDrosje(drosje: DrosjeInfo?): FaktaDrosjeInfo? =
        drosje?.let {
            FaktaDrosjeInfo(
                harTTKort = it.harTTKort,
            )
        }

    private fun mapHovedytelse(hovedytelseAvsnitt: HovedytelseAvsnitt?) =
        FaktaHovedytelse(
            søknadsgrunnlag =
                hovedytelseAvsnitt?.let {
                    SøknadsgrunnlagHovedytelse(
                        hovedytelse = it.hovedytelse,
                        arbeidOgOpphold = faktaArbeidOgOppholdMapper.mapArbeidOgOpphold(hovedytelseAvsnitt.arbeidOgOpphold),
                        harNedsattArbeidsevne = it.harNedsattArbeidsevne,
                    )
                },
        )

    private fun mapUtdanning(utdanningAvsnitt: UtdanningAvsnitt?) =
        FaktaUtdanning(
            søknadsgrunnlag =
                utdanningAvsnitt?.let { avsnitt ->
                    SøknadsgrunnlagUtdanning(
                        aktiviteter = avsnitt.aktiviteter?.map { it.label },
                        annenUtdanning = avsnitt.annenUtdanning,
                        harRettTilUtstyrsstipend =
                            avsnitt.harRettTilUtstyrsstipend?.let {
                                HarRettTilUtstyrsstipendDto(
                                    erLærlingEllerLiknende = it.erLærlingEllerLiknende,
                                    harTidligereFullførtVgs = it.harTidligereFullførtVgs,
                                    tarOpplæringVgsSamtidig = it.tarOpplæringVgsSamtidig,
                                )
                            },
                        harFunksjonsnedsettelse = avsnitt.harFunksjonsnedsettelse,
                    )
                },
        )

    private fun mapBarn(
        grunnlagsdata: Grunnlag,
        søknad: SøknadPassAvBarn?,
        behandlingId: BehandlingId,
    ): List<FaktaBarn> {
        val søknadBarnPåIdent = søknad?.barn?.associateBy { it.ident } ?: emptyMap()
        if (søknad != null) {
            validerFinnesGrunnlagsdataForAlleBarnISøknad(grunnlagsdata, søknadBarnPåIdent)
        }
        val grunnlagsdataBarn = grunnlagsdata.personopplysninger.barn.associateBy { it.ident }
        val faktaGrunnlagPerBarn = grunnlagsdata.saksinformasjonAndreForeldre.associateBy { it.data.identBarn }

        return barnService.finnBarnPåBehandling(behandlingId).map { behandlingBarn ->
            val barnGrunnlagsdata =
                grunnlagsdataBarn[behandlingBarn.ident]
                    ?: error("Finner ikke barn med ident=${behandlingBarn.ident} på behandling=$behandlingId")

            val søknadgrunnlag =
                søknadBarnPåIdent[behandlingBarn.ident]?.let { søknadBarn ->
                    SøknadsgrunnlagBarn(
                        type = søknadBarn.data.type,
                        utgifter = søknadBarn.data.utgifter,
                        startetIFemte = søknadBarn.data.startetIFemte,
                        årsak = søknadBarn.data.årsak,
                    )
                }
            FaktaBarn(
                ident = behandlingBarn.ident,
                barnId = behandlingBarn.id,
                registergrunnlag =
                    RegistergrunnlagBarn(
                        navn = barnGrunnlagsdata.navn.visningsnavn(),
                        fødselsdato = barnGrunnlagsdata.fødselsdato,
                        alder = barnGrunnlagsdata.alder,
                        dødsdato = barnGrunnlagsdata.dødsdato,
                        saksinformasjonAndreForeldre =
                            mapSaksinformasjonAndreForeldre(
                                behandlingBarn,
                                faktaGrunnlagPerBarn,
                            ),
                    ),
                søknadgrunnlag = søknadgrunnlag,
                vilkårFakta =
                    VilkårFaktaBarn(
                        harFullførtFjerdetrinn = utledHarFullførtFjerdetrinn(barnGrunnlagsdata, søknadgrunnlag),
                    ),
            )
        }
    }

    private fun mapSaksinformasjonAndreForeldre(
        behandlingBarn: BehandlingBarn,
        faktaGrunnlagPerBarn: Map<String, GeneriskFaktaGrunnlag<FaktaGrunnlagBarnAndreForeldreSaksinformasjon>>,
    ): SaksinformasjonAndreForeldre? =
        faktaGrunnlagPerBarn[behandlingBarn.ident]
            ?.let { fakta ->
                SaksinformasjonAndreForeldre(
                    hentetTidspunkt = fakta.sporbar.opprettetTid,
                    harBehandlingUnderArbeid = fakta.data.andreForeldre.any { it.harBehandlingUnderArbeid },
                    vedtaksperioderBarn =
                        fakta.data.andreForeldre
                            .flatMap { it.vedtaksperioderBarn }
                            .sorted(),
                    barnetilsynEF = mapBarnetilsynEF(fakta.data.andreForeldre),
                )
            }

    private fun mapBarnetilsynEF(andreForeldre: List<FaktaGrunnlagAnnenForelderSaksinformasjon>): BarnetilsynEF? {
        val resultater = andreForeldre.mapNotNull { it.barnetilsynEF }
        val førsteResultat = resultater.firstOrNull() ?: return null
        return førsteResultat.copy(
            perioder = resultater.flatMap { it.perioder }.distinct().sortedBy { it.fom },
        )
    }

    private fun utledHarFullførtFjerdetrinn(
        barnGrunnlagsdata: GrunnlagBarn,
        søknadgrunnlag: SøknadsgrunnlagBarn?,
    ): JaNei? {
        val fødselsdato = barnGrunnlagsdata.fødselsdato ?: Fødselsnummer(barnGrunnlagsdata.ident).fødselsdato
        if (søknadgrunnlag?.startetIFemte == JaNei.JA) {
            return null
        }
        if (!harFullførtFjerdetrinn(fødselsdato, LocalDate.now())) {
            return JaNei.NEI
        }
        return null
    }

    private fun mapDokumentasjon(
        dokumentasjonListe: List<SøknadDokumentasjon>,
        journalpostId: String,
        grunnlagsdata: Grunnlag,
    ): FaktaDokumentasjon {
        val navn = grunnlagsdata.personopplysninger.barn.associate { it.ident to it.navn.fornavn }
        val dokumentasjon =
            dokumentasjonListe.map { dokumentasjon ->
                val navnBarn = dokumentasjon.identBarn?.let { navn[it] }?.let { " - $it" } ?: ""
                Dokumentasjon(
                    type = dokumentasjon.type.tittel + navnBarn,
                    dokumenter = dokumentasjon.dokumenter.map { Dokument(it.dokumentInfoId) },
                    identBarn = dokumentasjon.identBarn,
                )
            }
        return FaktaDokumentasjon(journalpostId, dokumentasjon)
    }

    private fun mapDokumentasjon(
        dokumentasjonListe: List<DokumentasjonBoutgifter>,
        journalpostId: String,
    ): FaktaDokumentasjon {
        val dokumentasjon =
            dokumentasjonListe.map {
                Dokumentasjon(type = it.tittel, dokumenter = listOf(Dokument(it.dokumentInfoId)))
            }
        return FaktaDokumentasjon(journalpostId, dokumentasjon)
    }

//    private fun mapDokumentasjon(
//        dokumentasjonListe: List<SøknadDokumentasjon>,
//        journalpostId: String,
//    ): FaktaDokumentasjon =
//        FaktaDokumentasjon(
//            journalpostId = journalpostId,
//            dokumentasjon =
//                dokumentasjonListe.map { dokumentasjon ->
//                    Dokumentasjon(
//                        type = dokumentasjon.type.tittel,
//                        dokumenter = dokumentasjon.dokumenter.map { Dokument(it.dokumentInfoId) },
//                    )
//                },
//        )

    private fun mapDokumentasjonDagligReise(
        dokumentasjonListe: List<DokumentasjonDagligReise>,
        journalpostId: String,
    ): FaktaDokumentasjon {
        val dokumentasjon =
            dokumentasjonListe.map {
                Dokumentasjon(type = it.tittel, dokumenter = listOf(Dokument(it.dokumentInfoId)))
            }
        return FaktaDokumentasjon(journalpostId, dokumentasjon)
    }

    private fun validerFinnesGrunnlagsdataForAlleBarnISøknad(
        grunnlagsdata: Grunnlag,
        søknadBarnPåIdent: Map<String, SøknadBarn>,
    ) {
        val identerIGrunnlagsdata =
            grunnlagsdata.personopplysninger.barn
                .map { it.ident }
                .toSet()
        val identerSomManglerGrunnlagsdata = søknadBarnPåIdent.keys.filterNot { identerIGrunnlagsdata.contains(it) }
        if (identerSomManglerGrunnlagsdata.isNotEmpty()) {
            val kommaseparerteIdenter = identerSomManglerGrunnlagsdata.joinToString(",")
            error("Mangler grunnlagsdata for barn i søknad ($kommaseparerteIdenter)")
        }
    }
}
