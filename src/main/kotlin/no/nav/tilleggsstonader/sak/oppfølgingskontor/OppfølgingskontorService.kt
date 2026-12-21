package no.nav.tilleggsstonader.sak.oppfølgingskontor

import no.nav.tilleggsstonader.libs.spring.cache.getNullable
import no.nav.tilleggsstonader.libs.unleash.UnleashService
import no.nav.tilleggsstonader.sak.infrastruktur.unleash.Toggle
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.cache.CacheManager
import org.springframework.stereotype.Service

@Service
class OppfølgingskontorService(
    @Qualifier("longCache")
    private val longCacheManager: CacheManager,
    private val oppfolgingsenhetClient: OppfolgingsenhetClient,
    private val aoOppfolgingskontorClient: AoOppfolgingskontorClient,
    private val unleashService: UnleashService,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun hentOppfølgingskontoropplysninger(personIdent: String): Oppfølgingskontoropplysninger {
        if (unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR)) {
            return hentKontoropplysningerFraAo(personIdent)
        }

        val enhet =
            hentOppfølgingsenhetFraVeilarboppfolging(personIdent)
                ?: error("Finner ikke oppfølgingsenhet for person")
        return Oppfølgingskontoropplysninger(nåværendeTilhørighet = enhet, historikk = null)
    }

    /**
     * Henter kun brukers nåværende kontor, uten å se på historikk. Returnerer null om bruker ikke har et kontor.
     */
    fun hentNåværendeKontor(personIdent: String): Oppfolgingsenhet? =
        if (unleashService.isEnabled(Toggle.BRUK_AO_OPPFOLGINGSKONTOR)) {
            aoOppfolgingskontorClient.hentKontortilhørighet(personIdent)?.tilOppfolgingsenhet()
        } else {
            hentOppfølgingsenhetFraVeilarboppfolging(personIdent)
        }

    private fun hentOppfølgingsenhetFraVeilarboppfolging(personIdent: String): Oppfolgingsenhet? =
        longCacheManager.getNullable("brukers-nav-kontor", personIdent) {
            oppfolgingsenhetClient.hentOppfølgingsenhet(personIdent)
        }

    private fun hentKontoropplysningerFraAo(personIdent: String): Oppfølgingskontoropplysninger {
        val oppslag = aoOppfolgingskontorClient.hentKontoropplysninger(personIdent)
        val kontor =
            Oppfølgingskontoropplysninger(
                nåværendeTilhørighet = oppslag.tilhørighet?.tilOppfolgingsenhet(),
                historikk = oppslag.historikk,
            )
        kontor.kildeVedAvvik()?.let { kilde ->
            logger.atInfo().addKeyValue("valgtKilde", kilde).log("Kontortilhørighet og kontorhistorikk ga ulike resultater")
        }
        return kontor
    }

    private fun Kontortilhørighet.tilOppfolgingsenhet() = Oppfolgingsenhet(kontorId, kontorNavn, kontorType)
}
