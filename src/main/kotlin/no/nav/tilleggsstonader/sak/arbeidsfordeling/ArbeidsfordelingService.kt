package no.nav.tilleggsstonader.sak.arbeidsfordeling

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.felles.tilTema
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningDto
import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningType
import no.nav.tilleggsstonader.libs.log.SecureLogger.secureLogger
import no.nav.tilleggsstonader.libs.spring.cache.getValue
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.sak.felles.domain.skalVurdereEvtBarnSinAdressebeskyttelse
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import no.nav.tilleggsstonader.sak.opplysninger.egenansatt.EgenAnsattService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.domain.AdressebeskyttelseForPerson
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.tilDiskresjonskode
import no.nav.tilleggsstonader.sak.tilgang.TilgangskontrollUtil.høyesteGraderingen
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.cache.CacheManager
import org.springframework.stereotype.Component

@Component
class ArbeidsfordelingService(
    @Qualifier("shortCache")
    private val cacheManager: CacheManager,
    @Qualifier("longCache")
    private val longCacheManager: CacheManager,
    private val arbeidsfordelingClient: ArbeidsfordelingClient,
    private val oppfolgingsenhetClient: OppfolgingsenhetClient,
    private val personService: PersonService,
    private val egenAnsattService: EgenAnsattService,
    private val aoOppfolgingskontorClient: AoOppfolgingskontorClient,
    private val unleashService: UnleashService,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    companion object {
        const val MASKINELL_JOURNALFOERENDE_ENHET = "9999"
        const val GEOGRAFISK_TILKNYTTING_OSLO = "0301"
    }

    fun hentNavEnhetId(
        ident: String,
        stønadstype: Stønadstype,
        oppgavetype: Oppgavetype,
    ) = when (oppgavetype) {
        Oppgavetype.VurderHenvendelse -> hentNavEnhetForOppfølging(ident, stønadstype, oppgavetype)?.enhetNr
        else -> hentNavEnhet(ident, stønadstype)?.enhetNr
    }

    fun hentNavEnhet(
        ident: String,
        stønadstype: Stønadstype,
    ): Arbeidsfordelingsenhet? {
        val kriterie = lagArbeidsfordelingKritierieForPerson(ident, stønadstype)
        val enheter = finnArbeidsfordelingsenhet(kriterie)
        return enheter.firstOrNull()
    }

    fun hentNavEnhetForOppfølging(
        ident: String,
        stønadstype: Stønadstype,
        oppgavetype: Oppgavetype,
    ): Arbeidsfordelingsenhet? {
        val arbeidsfordelingskriterie =
            lagArbeidsfordelingKritierieForPerson(
                personIdent = ident,
                stønadstype = stønadstype,
                oppgavetype = oppgavetype,
            )
        return finnArbeidsfordelingsenhet(arbeidsfordelingskriterie)
            .firstOrNull() ?: error("Fant ikke Nav-enhet for oppgave av type $oppgavetype")
    }

    private fun finnArbeidsfordelingsenhet(arbeidsfordelingskriterie: ArbeidsfordelingKriterie): List<Arbeidsfordelingsenhet> =
        cacheManager.getValue("arbeidsfordeling", arbeidsfordelingskriterie) {
            val enheter = arbeidsfordelingClient.finnArbeidsfordelingsenhet(arbeidsfordelingskriterie)
            if (enheter.size != 1) {
                logger.warn("Fant enheter=$enheter for $arbeidsfordelingskriterie")
            }
            enheter
        }

    fun hentNavEnhetIdEllerBrukMaskinellEnhetHvisNull(
        personIdent: String,
        stønadstype: Stønadstype,
    ): String = hentNavEnhet(personIdent, stønadstype)?.enhetNr ?: MASKINELL_JOURNALFOERENDE_ENHET

    fun hentBrukersNavKontor(personIdent: String): BrukersNavKontor {
        if (unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR)) {
            return hentKontoropplysningerFraAo(personIdent)
        }

        val enhet =
            longCacheManager.getValue("brukers-nav-kontor", personIdent) {
                oppfolgingsenhetClient.hentOppfølgingsenhet(personIdent)
                    ?: error("Finner ikke oppfølgingsenhet for person")
            }
        return BrukersNavKontor(nåværendeTilhørighet = enhet, historikk = null)
    }

    private fun hentKontoropplysningerFraAo(personIdent: String): BrukersNavKontor {
        val oppslag = aoOppfolgingskontorClient.hentKontoropplysninger(personIdent)
        val kontor =
            BrukersNavKontor(
                nåværendeTilhørighet = oppslag.tilhørighet?.let { Oppfolgingsenhet(it.kontorId, it.kontorNavn, it.kontorType) },
                historikk = oppslag.historikk,
            )
        kontor.kildeVedAvvik()?.let { kilde ->
            logger.atInfo().addKeyValue("valgtKilde", kilde).log("Kontortilhørighet og kontorhistorikk ga ulike resultater")
        }
        return kontor
    }

    private fun lagArbeidsfordelingKritierieForPerson(
        personIdent: String,
        stønadstype: Stønadstype,
        oppgavetype: Oppgavetype? = null,
    ): ArbeidsfordelingKriterie {
        val adressebeskyttelseForPerson = hentAdressebeskyttelse(personIdent, stønadstype)
        val geografiskTilknytning = utledGeografiskTilknytningKode(personService.hentGeografiskTilknytning(personIdent))
        val diskresjonskode = høyesteGraderingen(adressebeskyttelseForPerson).tilDiskresjonskode()

        return ArbeidsfordelingKriterie(
            tema = stønadstype.tilTema().name,
            diskresjonskode = diskresjonskode,
            geografiskOmraade = geografiskTilknytning ?: GEOGRAFISK_TILKNYTTING_OSLO,
            skjermet = erEgenAnsatt(adressebeskyttelseForPerson),
            oppgavetype = oppgavetype,
        )
    }

    private fun hentAdressebeskyttelse(
        personIdent: String,
        stønadstype: Stønadstype,
    ): AdressebeskyttelseForPerson =
        if (stønadstype.skalVurdereEvtBarnSinAdressebeskyttelse()) {
            personService.hentAdressebeskyttelseForPersonOgRelasjoner(personIdent)
        } else {
            personService.hentAdressebeskyttelse(personIdent)
        }

    private fun erEgenAnsatt(adressebeskyttelseForPerson: AdressebeskyttelseForPerson) =
        egenAnsattService
            .erEgenAnsatt(adressebeskyttelseForPerson.identerForEgenAnsattKontroll())
            .values
            .any { it.erEgenAnsatt }

    private fun utledGeografiskTilknytningKode(geografiskTilknytning: GeografiskTilknytningDto?): String? =
        geografiskTilknytning?.let {
            when (it.gtType) {
                GeografiskTilknytningType.BYDEL -> it.gtBydel
                GeografiskTilknytningType.KOMMUNE -> it.gtKommune
                GeografiskTilknytningType.UTLAND,
                GeografiskTilknytningType.UDEFINERT,
                -> {
                    secureLogger.info("Geografisk tilknytting=${it.gtType}")
                    null
                }
            }
        }
}
