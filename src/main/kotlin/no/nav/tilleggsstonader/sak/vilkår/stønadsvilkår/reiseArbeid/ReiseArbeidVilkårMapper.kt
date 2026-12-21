package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseArbeidOffentligTransport
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseArbeidPrivatBil
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseArbeidTaxi
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.FaktaReiseArbeidUbestemt
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.NødvendigUtgift
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.domain.ReiseArbeidVilkårFakta
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.domain.ReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.domain.ReiseArbeidVurdering
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.domain.SlettetReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidOffentligTransportDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidPrivatBilDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidTaxiDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.FaktaReiseArbeidUbestemtDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.LagreReiseArbeidVilkår
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.ReiseArbeidVilkårDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.ReiseArbeidVilkårFaktaDto
import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.reiseArbeid.dto.SlettReiseArbeidVilkårResultat

internal fun LagreReiseArbeidVilkår.tilDomene() = ReiseArbeidVurdering(reisedato = reisedato, svar = svar, fakta = fakta.tilDomene())

internal fun ReiseArbeidVilkår.tilDto() =
    ReiseArbeidVilkårDto(
        id = id,
        reisedato = reisedato,
        resultat = resultat,
        status = status,
        delvilkårsett = delvilkårsett,
        fakta = fakta.tilDto(),
        kanSlettesPermanent = kanSlettesPermanent,
        slettetKommentar = slettetKommentar,
    )

internal fun SlettetReiseArbeidVilkår.tilDto() =
    SlettReiseArbeidVilkårResultat(slettetPermanent = slettetPermanent, vilkår = vilkår.tilDto())

private fun ReiseArbeidVilkårFaktaDto.tilDomene(): ReiseArbeidVilkårFakta =
    when (this) {
        is FaktaReiseArbeidOffentligTransportDto ->
            FaktaReiseArbeidOffentligTransport(
                adresse = adresse,
                utgifterOffentligTransport = utgifterOffentligTransport,
                nødvendigUtgift = nødvendigUtgift.tilReiseArbeidDomene(),
            )
        is FaktaReiseArbeidPrivatBilDto ->
            FaktaReiseArbeidPrivatBil(
                adresse = adresse,
                totalReiseavstand = totalReiseavstand,
                nødvendigUtgift = nødvendigUtgift.tilReiseArbeidDomene(),
                bompenger = bompenger,
                fergekostnad = fergekostnad,
                parkering = parkering,
                piggdekkavgift = piggdekkavgift,
            )
        is FaktaReiseArbeidTaxiDto ->
            FaktaReiseArbeidTaxi(
                adresse = adresse,
                utgifterTaxi = utgifterTaxi,
                begrunnelse = begrunnelse,
                nødvendigUtgift = nødvendigUtgift.tilReiseArbeidDomene(),
            )
        is FaktaReiseArbeidUbestemtDto -> FaktaReiseArbeidUbestemt(adresse = adresse)
    }

private fun ReiseArbeidVilkårFakta.tilDto(): ReiseArbeidVilkårFaktaDto =
    when (this) {
        is FaktaReiseArbeidOffentligTransport ->
            FaktaReiseArbeidOffentligTransportDto(
                adresse = adresse,
                utgifterOffentligTransport = utgifterOffentligTransport,
                nødvendigUtgift = nødvendigUtgift.tilDto(),
            )
        is FaktaReiseArbeidPrivatBil ->
            FaktaReiseArbeidPrivatBilDto(
                adresse = adresse,
                totalReiseavstand = totalReiseavstand,
                nødvendigUtgift = nødvendigUtgift.tilDto(),
                bompenger = bompenger,
                fergekostnad = fergekostnad,
                parkering = parkering,
                piggdekkavgift = piggdekkavgift,
            )
        is FaktaReiseArbeidTaxi ->
            FaktaReiseArbeidTaxiDto(
                adresse = adresse,
                utgifterTaxi = utgifterTaxi,
                begrunnelse = begrunnelse,
                nødvendigUtgift = nødvendigUtgift.tilDto(),
            )
        is FaktaReiseArbeidUbestemt -> FaktaReiseArbeidUbestemtDto(adresse = adresse)
    }

private fun NødvendigUtgiftDto.tilReiseArbeidDomene() =
    NødvendigUtgift(erUtgiftenNødvendig = erUtgiftenNødvendig, begrunnelse = begrunnelse)

private fun NødvendigUtgift.tilDto() = NødvendigUtgiftDto(erUtgiftenNødvendig = erUtgiftenNødvendig, begrunnelse = begrunnelse)
