package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.FaktaDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.domain.VilkårDagligReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReiseOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReisePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDagligReiseUbestemtDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.FaktaDelperiodePrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dagligReise.dto.VilkårDagligReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.tilDto

object VilkårDagligReiseDtoMapper {
    fun VilkårDagligReise.tilDto(aktivitetType: String? = null) =
        VilkårDagligReiseDto(
            id = this.id,
            globalId = this.globalId,
            fom = this.fom,
            tom = this.tom,
            adresse = fakta.adresse,
            reiseId = fakta.reiseId,
            resultat = this.resultat,
            status = this.status,
            delvilkårsett = this.delvilkårsett.map { it.tilDto() },
            fakta = this.fakta.tilDto(aktivitetType = aktivitetType),
            slettetKommentar = this.slettetKommentar,
        )

    private fun FaktaDagligReise.tilDto(aktivitetType: String? = null): FaktaDagligReiseDto =
        when (this) {
            is FaktaOffentligTransport -> this.tilDto()
            is FaktaPrivatBil -> this.tilDto(aktivitetType = aktivitetType ?: error("aktivitetType må være satt for privat bil"))
            is FaktaUbestemtType -> FaktaDagligReiseUbestemtDto
        }

    private fun FaktaOffentligTransport.tilDto() =
        FaktaDagligReiseOffentligTransportDto(
            reisedagerPerUke = reisedagerPerUke,
            prisEnkelbillett = prisEnkelbillett,
            prisSyvdagersbillett = prisSyvdagersbillett,
            prisTrettidagersbillett = prisTrettidagersbillett,
            tiltaksvariant = tiltaksvariant,
        )

    private fun FaktaPrivatBil.tilDto(aktivitetType: String) =
        FaktaDagligReisePrivatBilDto(
            totalReiseavstand = totalReiseavstand,
            faktaDelperioder =
                faktaDelperioder.map {
                    FaktaDelperiodePrivatBilDto(
                        fom = it.fom,
                        tom = it.tom,
                        reisedagerPerUke = it.reisedagerPerUke,
                        bompengerPerDag = it.bompengerPerDag,
                        fergekostnadPerDag = it.fergekostnadPerDag,
                        skalBehandlesManuelt = it.skalBehandlesManuelt,
                        begrunnelseManuellBehandling = it.begrunnelseManuellBehandling,
                    )
                },
            adresse = adresse,
            aktivitetId = aktivitetId,
            aktivitetType = aktivitetType,
        )
}
