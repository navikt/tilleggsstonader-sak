package no.nav.tilleggsstonader.sak.nvdbApi

import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import net.javacrumbs.shedlock.core.LockProvider
import net.javacrumbs.shedlock.core.SimpleLock
import org.junit.jupiter.api.Test
import java.util.Optional

class NvdbBomstasjonOppdateringJobbTest {
    private val oppdateringService = mockk<NvdbBomstasjonOppdateringService>()
    private val lockProvider = mockk<LockProvider>()
    private val jobb = NvdbBomstasjonOppdateringJobb(oppdateringService, lockProvider)

    @Test
    fun `oppdaterer ved oppstart når ingenting er lagret`() {
        every { oppdateringService.harLagredeBomstasjoner() } returns false
        justRun { oppdateringService.oppdater() }
        every { lockProvider.lock(any()) } returns Optional.of(mockk<SimpleLock>(relaxed = true))

        jobb.onApplicationEvent(mockk())

        verify(exactly = 1) { oppdateringService.oppdater() }
    }

    @Test
    fun `oppdaterer ikke ved oppstart når datasett er lagret`() {
        every { oppdateringService.harLagredeBomstasjoner() } returns true

        jobb.onApplicationEvent(mockk())

        verify(exactly = 0) { oppdateringService.oppdater() }
    }

    @Test
    fun `oppdaterer ikke når en annen pod har låsen`() {
        every { oppdateringService.harLagredeBomstasjoner() } returns false
        every { lockProvider.lock(any()) } returns Optional.empty()

        jobb.oppdaterDaglig()

        verify(exactly = 0) { oppdateringService.oppdater() }
    }
}
