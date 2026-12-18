package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid

import no.nav.security.token.support.core.api.ProtectedWithClaims
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.tilgang.AuditLoggerEvent
import no.nav.tilleggsstonader.sak.tilgang.TilgangService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.VilkårType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelstrukturDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.hentVilkårsregel
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggRegelstrukturFraVilkårregel.tilRegelstruktur
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.LagreReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.ReiseArbeidVilkårDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.SlettReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.SlettReiseArbeidVilkårResultat
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@ProtectedWithClaims(issuer = "azuread")
@RestController
@RequestMapping("/api/vilkar/reise-arbeid")
class ReiseArbeidVilkårController(
    private val service: ReiseArbeidVilkårService,
    private val tilgangService: TilgangService,
) {
    @GetMapping("regler")
    fun regler(): RegelstrukturDto = hentVilkårsregel(vilkårType = VilkårType.REISE_ARBEID).tilRegelstruktur()

    @GetMapping("{behandlingId}")
    fun hent(
        @PathVariable behandlingId: BehandlingId,
    ): List<ReiseArbeidVilkårDto> {
        tilgangService.settBehandlingsdetaljerForRequest(behandlingId)
        tilgangService.validerLesetilgangTilBehandling(behandlingId)
        return service.hent(behandlingId = behandlingId).map { it.tilDto() }
    }

    @PostMapping("{behandlingId}")
    fun opprett(
        @PathVariable behandlingId: BehandlingId,
        @RequestBody request: LagreReiseArbeidVilkår,
    ): ReiseArbeidVilkårDto {
        validerSkrivetilgang(behandlingId = behandlingId, hendelse = AuditLoggerEvent.CREATE)
        return service.lagre(behandlingId = behandlingId, vilkårId = null, vurdering = request.tilDomene()).tilDto()
    }

    @PutMapping("{behandlingId}/{vilkårId}")
    fun oppdater(
        @PathVariable behandlingId: BehandlingId,
        @PathVariable vilkårId: VilkårId,
        @RequestBody request: LagreReiseArbeidVilkår,
    ): ReiseArbeidVilkårDto {
        validerSkrivetilgang(behandlingId = behandlingId, hendelse = AuditLoggerEvent.UPDATE)
        return service.lagre(behandlingId = behandlingId, vilkårId = vilkårId, vurdering = request.tilDomene()).tilDto()
    }

    @DeleteMapping("{behandlingId}/{vilkårId}")
    fun slett(
        @PathVariable behandlingId: BehandlingId,
        @PathVariable vilkårId: VilkårId,
        @RequestBody request: SlettReiseArbeidVilkår,
    ): SlettReiseArbeidVilkårResultat {
        validerSkrivetilgang(behandlingId = behandlingId, hendelse = AuditLoggerEvent.DELETE)
        return service.slett(behandlingId = behandlingId, vilkårId = vilkårId, kommentar = request.kommentar).tilDto()
    }

    private fun validerSkrivetilgang(
        behandlingId: BehandlingId,
        hendelse: AuditLoggerEvent,
    ) {
        tilgangService.settBehandlingsdetaljerForRequest(behandlingId)
        tilgangService.validerSkrivetilgangTilBehandling(behandlingId, hendelse)
    }
}
