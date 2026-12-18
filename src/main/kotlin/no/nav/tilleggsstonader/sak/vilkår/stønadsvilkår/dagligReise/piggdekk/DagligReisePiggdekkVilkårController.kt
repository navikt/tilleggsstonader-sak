package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk

import no.nav.security.token.support.core.api.ProtectedWithClaims
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.VilkårId
import no.nav.tilleggsstonader.sak.tilgang.AuditLoggerEvent
import no.nav.tilleggsstonader.sak.tilgang.TilgangService
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.VilkårDagligReisePiggdekkDtoMapper.tilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.VilkårDagligReisePiggdekkMapper.mapTilVilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.domain.VilkårDagligReisePiggdekk
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.LagreVilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.SlettVilkårDagligReisePiggdekkResultatDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.SlettVilkårRequestDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.piggdekk.dto.VilkårDagligReisePiggdekkDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.RegelstrukturDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.mapping.ByggRegelstrukturFraVilkårregel.tilRegelstruktur
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler.vilkår.DagligReisePiggdekkRegel
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.VilkårperiodeService
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping(path = ["/api/vilkar/daglig-reise/piggdekk"])
@ProtectedWithClaims(issuer = "azuread")
class DagligReisePiggdekkVilkårController(
    private val tilgangService: TilgangService,
    private val dagligReisePiggdekkVilkårService: DagligReisePiggdekkVilkårService,
    private val vilkårperiodeService: VilkårperiodeService,
) {
    @GetMapping("regler")
    fun regler(): RegelstrukturDto = DagligReisePiggdekkRegel().tilRegelstruktur()

    @GetMapping("{behandlingId}")
    fun hentVilkår(
        @PathVariable behandlingId: BehandlingId,
    ): List<VilkårDagligReisePiggdekkDto> {
        tilgangService.settBehandlingsdetaljerForRequest(behandlingId)
        tilgangService.validerLesetilgangTilBehandling(behandlingId)

        return dagligReisePiggdekkVilkårService.hentVilkårForBehandling(behandlingId).map { it.tilDtoMedAktivitetType() }
    }

    @PostMapping("{behandlingId}")
    fun opprettVilkår(
        @PathVariable behandlingId: BehandlingId,
        @RequestBody lagreVilkårDto: LagreVilkårDagligReisePiggdekkDto,
    ): VilkårDagligReisePiggdekkDto {
        tilgangService.settBehandlingsdetaljerForRequest(behandlingId)
        tilgangService.validerSkrivetilgangTilBehandling(behandlingId, AuditLoggerEvent.CREATE)

        return dagligReisePiggdekkVilkårService
            .opprettNyttVilkår(
                nyttVilkår = lagreVilkårDto.tilDomene(),
                behandlingId = behandlingId,
            ).tilDtoMedAktivitetType()
    }

    @PutMapping("{behandlingId}/{vilkårId}")
    fun oppdaterVilkår(
        @PathVariable behandlingId: BehandlingId,
        @PathVariable vilkårId: VilkårId,
        @RequestBody lagreVilkårDto: LagreVilkårDagligReisePiggdekkDto,
    ): VilkårDagligReisePiggdekkDto {
        tilgangService.settBehandlingsdetaljerForRequest(behandlingId)
        tilgangService.validerSkrivetilgangTilBehandling(behandlingId, AuditLoggerEvent.UPDATE)

        return dagligReisePiggdekkVilkårService
            .oppdaterVilkår(
                nyttVilkår = lagreVilkårDto.tilDomene(),
                vilkårId = vilkårId,
                behandlingId = behandlingId,
            ).tilDtoMedAktivitetType()
    }

    @DeleteMapping("{behandlingId}/{vilkårId}")
    fun slettVilkår(
        @PathVariable behandlingId: BehandlingId,
        @PathVariable vilkårId: VilkårId,
        @RequestBody slettVilkårRequestDto: SlettVilkårRequestDto,
    ): SlettVilkårDagligReisePiggdekkResultatDto {
        tilgangService.settBehandlingsdetaljerForRequest(behandlingId)
        tilgangService.validerSkrivetilgangTilBehandling(behandlingId, AuditLoggerEvent.DELETE)

        val slettetVilkårResultat =
            dagligReisePiggdekkVilkårService
                .slettVilkår(
                    behandlingId = behandlingId,
                    vilkårId = vilkårId,
                    slettetKommentar = slettVilkårRequestDto.kommentar,
                )

        return SlettVilkårDagligReisePiggdekkResultatDto(
            slettetPermanent = slettetVilkårResultat.slettetPermanent,
            vilkår = slettetVilkårResultat.vilkår.mapTilVilkårDagligReisePiggdekk().tilDtoMedAktivitetType(),
        )
    }

    private fun VilkårDagligReisePiggdekk.tilDtoMedAktivitetType(): VilkårDagligReisePiggdekkDto {
        val aktivitet = fakta?.let { vilkårperiodeService.hentAktivitet(it.aktivitetId, behandlingId) }
        return tilDto(
            aktivitetType =
                aktivitet
                    ?.faktaOgVurdering
                    ?.type
                    ?.vilkårperiodeType
                    ?.name,
        )
    }
}
