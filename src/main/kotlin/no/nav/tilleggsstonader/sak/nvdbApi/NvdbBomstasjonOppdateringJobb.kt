package no.nav.tilleggsstonader.sak.nvdbApi

import net.javacrumbs.shedlock.core.DefaultLockingTaskExecutor
import net.javacrumbs.shedlock.core.LockConfiguration
import net.javacrumbs.shedlock.core.LockProvider
import no.nav.tilleggsstonader.libs.log.mdc.MDCConstants
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationListener
import org.springframework.context.annotation.Profile
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Oppdaterer bomstasjoner fra NVDB hver natt, og ved oppstart hvis vi ikke har lagret noe ennå.
 * Begge kjøringene bruker samme ShedLock-lås, slik at bare én pod henter om gangen.
 */
@Component
@Profile("!integrasjonstest")
class NvdbBomstasjonOppdateringJobb(
    private val oppdateringService: NvdbBomstasjonOppdateringService,
    lockProvider: LockProvider,
) : ApplicationListener<ApplicationReadyEvent> {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val lockingTaskExecutor = DefaultLockingTaskExecutor(lockProvider)

    @Scheduled(cron = HVER_DAG_KL_02, zone = "Europe/Oslo")
    fun oppdaterDaglig() {
        oppdaterMedLås()
    }

    override fun onApplicationEvent(event: ApplicationReadyEvent) {
        try {
            if (!oppdateringService.harLagredeBomstasjoner()) {
                oppdaterMedLås()
            }
        } catch (e: Exception) {
            logger.warn("Feilet oppstartssjekk av bomstasjoner fra NVDB feiltype=${e.javaClass.simpleName}")
        }
    }

    private fun oppdaterMedLås() {
        try {
            MDC.put(MDCConstants.MDC_CALL_ID, UUID.randomUUID().toString())
            lockingTaskExecutor.executeWithLock(
                Runnable { oppdateringService.oppdater() },
                LockConfiguration(Instant.now(), LÅSNAVN, LOCK_AT_MOST_FOR, LOCK_AT_LEAST_FOR),
            )
        } finally {
            MDC.remove(MDCConstants.MDC_CALL_ID)
        }
    }

    companion object {
        private const val HVER_DAG_KL_02 = "0 0 2 * * *"
        private const val LÅSNAVN = "nvdbBomstasjonOppdatering"
        private val LOCK_AT_MOST_FOR = Duration.ofMinutes(15)
        private val LOCK_AT_LEAST_FOR = Duration.ofMinutes(5)
    }
}
