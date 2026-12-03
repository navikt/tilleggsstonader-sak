package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.NødvendigUtgift
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.tilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.AktivitetMedParaplyvilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaReiseROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.FaktaUbestemtType
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.LagretVilkårROAH
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårMidlertidigBosted
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.domain.VilkårReise
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.AktivitetMedReiserDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHPrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.FaktaROAHUbestemtDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.VilkårMidlertidigBostedDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.VilkårROAHDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseOppstartAvslutningHjemreise.dto.VilkårROAHReiseDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType

object VilkårROAHDtoMapper {
    fun AktivitetMedParaplyvilkår.tilDto() =
        AktivitetMedReiserDto(
            aktivitetId = aktivitet.globalId,
            aktivitetType = aktivitet.type as AktivitetType,
            tiltaksvariant = aktivitet.tiltaksvariant,
            fom = aktivitet.fom,
            tom = aktivitet.tom,
            reiser = this.paraplyvilkår.flatMap { paraply -> paraply.reiser.map { it.tilDto(paraply) } }.sortedBy { it.fom },
            paraplyvilkår = this.paraplyvilkår.map { it.tilDto() },
        )

    fun LagretVilkårROAH.tilDto(): VilkårROAHDto =
        when (val vilkår = this.vilkår) {
            is VilkårReise -> vilkår.tilDto(paraply)
            is VilkårMidlertidigBosted -> vilkår.tilDto()
        }

    fun VilkårMidlertidigBosted.tilDto() =
        VilkårMidlertidigBostedDto(
            id = this.id,
            globalId = this.globalId,
            fom = this.fom,
            tom = this.tom,
            aktivitetId = this.aktivitetId,
            resultat = this.resultat,
            status = this.status,
            delvilkårsett = this.delvilkårsett.map { it.tilDto() },
            fakta = this.fakta.tilDto(),
            slettetKommentar = this.slettetKommentar,
        )

    /** Aktivitet, referanse og resultat hentes fra [paraply], som reisen hører til. */
    fun VilkårReise.tilDto(paraply: VilkårMidlertidigBosted) =
        VilkårROAHReiseDto(
            id = this.id,
            globalId = this.globalId,
            fom = this.fom,
            tom = this.tom,
            reiseId = this.reiseId,
            aktivitetId = paraply.aktivitetId,
            resultat = paraply.utledResultat(this),
            status = this.status,
            delvilkårsett = this.delvilkårsett.map { it.tilDto() },
            fakta = this.fakta.tilDto(),
            slettetKommentar = this.slettetKommentar,
            parentVilkår = paraply.globalId,
        )

    private fun FaktaReiseROAH.tilDto(): FaktaROAHReiseDto =
        when (this) {
            is FaktaOffentligTransport -> this.tilDto()
            is FaktaPrivatBil -> this.tilDto()
            is FaktaUbestemtType -> FaktaROAHUbestemtDto(typeReiseformål = typeReiseformål)
        }

    private fun FaktaOffentligTransport.tilDto() =
        FaktaROAHOffentligTransportDto(
            typeReiseformål = this.typeReiseformål,
            nødvendigUtgift = nødvendigUtgift.tilDto(),
            utgifterOffentligTransport = this.utgifterOffentligTransport,
            begrunnelse = this.begrunnelse,
        )

    private fun FaktaPrivatBil.tilDto() =
        FaktaROAHPrivatBilDto(
            typeReiseformål = this.typeReiseformål,
            nødvendigUtgift = nødvendigUtgift.tilDto(),
            reiseavstand = this.reiseavstand,
            bompenger = this.bompenger,
            fergekostnad = this.fergekostnad,
            parkering = this.parkering,
            piggdekkavgift = this.piggdekkavgift,
            begrunnelse = this.begrunnelse,
        )

    private fun NødvendigUtgift.tilDto() =
        NødvendigUtgiftDto(
            erUtgiftenNødvendig = this.erUtgiftenNødvendig,
            begrunnelse = this.begrunnelse,
        )

    private fun FaktaMidlertidigBosted.tilDto() =
        FaktaMidlertidigBostedDto(
            fraAdresse = this.fraAdresse,
            tilAdresse = this.tilAdresse,
            antallHjemreiserOrdinærKvote = this.antallHjemreiserOrdinærKvote,
            begrunnelseAntallHjemreiser = this.begrunnelseAntallHjemreiser,
        )
}
