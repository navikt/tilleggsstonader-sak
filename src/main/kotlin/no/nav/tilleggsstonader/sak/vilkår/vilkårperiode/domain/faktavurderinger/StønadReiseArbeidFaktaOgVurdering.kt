package no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger

import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.MålgruppeType

sealed interface MålgruppeReiseArbeid : MålgruppeFaktaOgVurdering {
    override val type: MålgruppeReiseArbeidType
    override val fakta: IngenFakta get() = IngenFakta
    override val vurderinger: IngenVurderinger get() = IngenVurderinger
}

data object ArbeidssøkerReiseArbeid : MålgruppeReiseArbeid {
    override val type = MålgruppeReiseArbeidType.ARBEIDSSØKER_REISE_ARBEID
}

data object IngenMålgruppeReiseArbeid : MålgruppeReiseArbeid {
    override val type = MålgruppeReiseArbeidType.INGEN_MÅLGRUPPE_REISE_ARBEID
}

enum class MålgruppeReiseArbeidType(
    override val vilkårperiodeType: MålgruppeType,
) : TypeMålgruppeOgVurdering {
    ARBEIDSSØKER_REISE_ARBEID(MålgruppeType.ARBEIDSSØKER),
    INGEN_MÅLGRUPPE_REISE_ARBEID(MålgruppeType.INGEN_MÅLGRUPPE),
}
