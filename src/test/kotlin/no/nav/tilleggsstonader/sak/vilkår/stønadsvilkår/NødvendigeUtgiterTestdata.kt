package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår

import no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.dto.NødvendigUtgiftDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei

fun nødvendigUtgiftDto(
    erUtgiftenNødvendig: SvarJaNei = SvarJaNei.JA,
    begrunnelse: String = "Begrunnelse",
) = NødvendigUtgiftDto(
    erUtgiftenNødvendig = erUtgiftenNødvendig,
    begrunnelse = begrunnelse,
)
