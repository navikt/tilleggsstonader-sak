package no.nav.tilleggsstonader.sak.opplysninger.fullmakt

import no.nav.security.token.support.core.api.ProtectedWithClaims
import no.nav.tilleggsstonader.kontrakter.felles.IdentRequest
import no.nav.tilleggsstonader.sak.opplysninger.fullmakt.dto.FullmektigDto
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.tilgang.AuditLoggerEvent
import no.nav.tilleggsstonader.sak.tilgang.TilgangService
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping(
    path = ["/api/fullmakt"],
    consumes = [MediaType.APPLICATION_JSON_VALUE],
    produces = [MediaType.APPLICATION_JSON_VALUE],
)
@ProtectedWithClaims(issuer = "azuread")
class FullmaktController(
    private val tilgangService: TilgangService,
    private val fullmaktService: FullmaktService,
    private val personService: PersonService,
) {
    @PostMapping("/fullmektige")
    fun hentFullmektige(
        @RequestBody fullmaktsgiver: IdentRequest,
    ): List<FullmektigDto> {
        tilgangService.validerTilgangTilPerson(personIdent = fullmaktsgiver.ident, event = AuditLoggerEvent.ACCESS)

        return fullmaktService.hentFullmektige(fullmaktsgiversIdent = fullmaktsgiver.ident).map { fullmektig ->
            tilgangService.validerTilgangTilPerson(
                personIdent = fullmektig.ident,
                event = AuditLoggerEvent.ACCESS,
            )
            FullmektigDto(
                fullmektigIdent = fullmektig.ident,
                fullmektigNavn = personService.hentVisningsnavnForPerson(personIdent = fullmektig.ident),
                gyldigFraOgMed = fullmektig.gyldigFraOgMed,
                gyldigTilOgMed = fullmektig.gyldigTilOgMed,
                temaer = fullmektig.temaer,
            )
        }
    }
}
