package no.nav.tilleggsstonader.sak.fagsak

import no.nav.security.token.support.core.api.ProtectedWithClaims
import no.nav.tilleggsstonader.kontrakter.felles.IdentRequest
import no.nav.tilleggsstonader.sak.fagsak.domain.FagsakPersonService
import no.nav.tilleggsstonader.sak.fagsak.dto.FagsakPersonDto
import no.nav.tilleggsstonader.sak.felles.domain.FagsakPersonId
import no.nav.tilleggsstonader.sak.tilgang.AuditLoggerEvent
import no.nav.tilleggsstonader.sak.tilgang.TilgangService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping(path = ["/api/fagsak-person"])
@ProtectedWithClaims(issuer = "azuread")
class FagsakPersonController(
    private val tilgangService: TilgangService,
    private val fagsakPersonService: FagsakPersonService,
    private val fagsakService: FagsakService,
) {
    @PostMapping
    fun hentEllerOpprettFagsakPerson(
        @RequestBody identRequest: IdentRequest,
    ): FagsakPersonId {
        tilgangService.validerTilgangTilPerson(identRequest.ident, AuditLoggerEvent.ACCESS)
        tilgangService.validerHarSaksbehandlerrolle()

        return fagsakPersonService.hentEllerOpprettPerson(identRequest.ident).id
    }

    @GetMapping("{fagsakPersonId}")
    fun hentFagsakPerson(
        @PathVariable fagsakPersonId: FagsakPersonId,
    ): FagsakPersonDto {
        tilgangService.validerTilgangTilFagsakPerson(fagsakPersonId, AuditLoggerEvent.ACCESS)
        val person = fagsakPersonService.hentPerson(fagsakPersonId)
        val fagsaker = fagsakService.finnFagsakerForFagsakPersonId(person.id)
        return FagsakPersonDto(
            id = person.id,
            tilsynBarn = fagsaker.passAvBarn?.id,
            læremidler = fagsaker.læremidler?.id,
            boutgifter = fagsaker.boutgifter?.id,
            dagligReiseTso = fagsaker.dagligReiseTso?.id,
            dagligReiseTsr = fagsaker.dagligReiseTsr?.id,
            reiseTilSamlingTso = fagsaker.reiseTilSamlingTso?.id,
            reiseTilSamlingTsr = fagsaker.reiseTilSamlingTsr?.id,
            reiseOppstartAvslutningHjemreiseTso = fagsaker.reiseOppstartAvslutningHjemreiseTso?.id,
            reiseOppstartAvslutningHjemreiseTsr = fagsaker.reiseOppstartAvslutningHjemreiseTsr?.id,
            flyttingTso = fagsaker.flyttingTso?.id,
            flyttingTsr = fagsaker.flyttingTsr?.id,
            reiseArbeid = fagsaker.reiseArbeid?.id,
        )
    }
}
