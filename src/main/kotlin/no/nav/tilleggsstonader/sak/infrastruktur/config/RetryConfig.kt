package no.nav.tilleggsstonader.sak.infrastruktur.config

import org.springframework.context.annotation.Configuration
import org.springframework.resilience.annotation.EnableResilientMethods

/**
 * proxyTargetClass = true fordi @Retryable står på implementasjonen (f.eks. PdlClientImpl), ikke på interfacet.
 * Med interface-proxy finner ikke Spring annotasjonen, og kallet prøves ikke på nytt.
 */
@Configuration
@EnableResilientMethods(proxyTargetClass = true)
class RetryConfig
