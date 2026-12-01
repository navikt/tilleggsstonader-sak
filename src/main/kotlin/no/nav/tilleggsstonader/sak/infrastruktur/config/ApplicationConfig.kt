package no.nav.tilleggsstonader.sak.infrastruktur.config

import net.javacrumbs.shedlock.core.LockProvider
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock
import no.nav.security.token.support.client.spring.oauth2.EnableOAuth2Client
import no.nav.security.token.support.spring.api.EnableJwtTokenValidation
import no.nav.tilleggsstonader.libs.http.config.RestTemplateConfiguration
import no.nav.tilleggsstonader.libs.http.config.RestclientConfiguration
import no.nav.tilleggsstonader.libs.log.filter.LogFilterConfiguration
import no.nav.tilleggsstonader.libs.unleash.UnleashConfiguration
import no.nav.tilleggsstonader.sak.infrastruktur.filter.NAVIdentFilter
import no.nav.tilleggsstonader.sak.infrastruktur.logging.BehandlingLogFilter
import no.nav.tilleggsstonader.sak.util.Applikasjonsversjon
import org.slf4j.LoggerFactory
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.resilience.annotation.EnableResilientMethods
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootConfiguration
@EnableJwtTokenValidation(ignore = ["org.springframework", "org.springdoc"])
@EnableOAuth2Client(cacheEnabled = true)
@Import(
    RestTemplateConfiguration::class,
    RestclientConfiguration::class,
    LogFilterConfiguration::class,
    UnleashConfiguration::class,
)
@EnableScheduling
@EnableResilientMethods(proxyTargetClass = true)
@EnableSchedulerLock(defaultLockAtMostFor = "10m")
class ApplicationConfig {
    private val logger = LoggerFactory.getLogger(javaClass)

    init {
        logger.info("Starter versjon=${Applikasjonsversjon.versjon}")
    }

    @Bean
    fun lockProvider(jdbcTemplate: JdbcTemplate): LockProvider =
        JdbcTemplateLockProvider(
            JdbcTemplateLockProvider.Configuration
                .builder()
                .withJdbcTemplate(jdbcTemplate)
                .usingDbTime()
                .build(),
        )

    @Bean
    fun behandlingLoggingFilter(): FilterRegistrationBean<BehandlingLogFilter> {
        val filterRegistration = FilterRegistrationBean<BehandlingLogFilter>()
        filterRegistration.setFilter(BehandlingLogFilter())
        filterRegistration.order = 1 // Samme nivå som LogFilter sånn at navIdent blir med på RequestTimeFilter
        return filterRegistration
    }

    @Bean
    fun navIdentFilter(): FilterRegistrationBean<NAVIdentFilter> {
        val filterRegistration = FilterRegistrationBean<NAVIdentFilter>()
        filterRegistration.setFilter(NAVIdentFilter())
        filterRegistration.order = 1 // Samme nivå som LogFilter sånn at navIdent blir med på RequestTimeFilter
        return filterRegistration
    }
}
