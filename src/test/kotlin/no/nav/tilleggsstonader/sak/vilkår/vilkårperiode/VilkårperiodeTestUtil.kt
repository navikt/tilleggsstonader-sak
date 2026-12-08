package no.nav.tilleggsstonader.sak.vilkår.vilkårperiode

import no.nav.tilleggsstonader.kontrakter.aktivitet.TypeAktivitet
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.util.Applikasjonsversjon
import no.nav.tilleggsstonader.sak.vedtak.læremidler.domain.Studienivå
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.AktivitetType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.GeneriskVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.MålgruppeType
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.ResultatVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.VilkårperiodeUtil.withTypeOrThrow
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.AAPLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.AAPPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.AktivitetFaktaOgVurdering
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.AktivitetspengerLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.AktivitetspengerPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.ArbeidssøkerFlyttingTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.DagpengerDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaAktivitetDagligReiseTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaAktivitetDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaAktivitetLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.FaktaAktivitetPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.IngenAktivitetBoutgifter
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.IngenAktivitetDagligReiseTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.IngenAktivitetLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.IngenAktivitetPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.IngenAktivitetReiseTilSamlingTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.IngenMålgruppeLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.IngenMålgruppePassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.InnsattIFengselDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.KvalifiseringsstønadDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.MålgruppeFaktaOgVurdering
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.NedsattArbeidsevneLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.NedsattArbeidsevnePassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.OmstillingsstønadLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.OmstillingsstønadPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.OpphørtOmstillingsstønadFlyttingTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.OpphørtOvergangsstønadFlyttingTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.OvergangssstønadLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.OvergangssstønadPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.ReellArbeidsøkerPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SvarJaNei
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SykepengerLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.SykepengerPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.TiltakBoutgifter
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.TiltakDagligReiseTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.TiltakDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.TiltakLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.TiltakPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.TiltakReiseTilSamlingTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.TiltakspengerDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UføretrygdLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UføretrygdPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UngdomsprogrammetDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UtdanningBoutgifter
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UtdanningDagligReiseTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UtdanningLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UtdanningPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UtdanningReiseTilSamlingTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.UtdanningReiseTilSamlingTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingAAP
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingAAPLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingAktivitetspenger
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingAktivitetspengerLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingAldersVilkår
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingDekketAvAnnetRegelverk
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingHarRettTilUtstyrsstipend
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingHarUtgifter
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingLønnet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingMedlemskap
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingMottarSykepengerForFulltidsstilling
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingNedsattArbeidsevne
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingNedsattArbeidsevneLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingOmstillingsstønad
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingTiltakBoutgifter
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingTiltakDagligReiseTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingTiltakDagligReiseTsr
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingTiltakLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingTiltakPassAvBarn
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingTiltakReiseTilSamlingTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingUføretrygd
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingUføretrygdLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingUtdanningDagligReiseTso
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.faktavurderinger.VurderingerUtdanningLæremidler
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.FaktaOgSvarAktivitetPassAvBarnDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.FaktaOgSvarDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.FaktaOgSvarMålgruppeDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.LagreVilkårperiode
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.dto.tilFaktaOgSvarDto
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.felles.Vilkårstatus
import java.time.LocalDate
import java.util.UUID

object VilkårperiodeTestUtil {
    fun målgruppe(
        behandlingId: BehandlingId = BehandlingId.random(),
        fom: LocalDate = LocalDate.now(),
        tom: LocalDate = LocalDate.now().plusDays(5),
        faktaOgVurdering: MålgruppeFaktaOgVurdering = faktaOgVurderingMålgruppe(),
        begrunnelse: String? = null,
        resultat: ResultatVilkårperiode = faktaOgVurdering.utledResultat(),
        slettetKommentar: String? = null,
        forrigeVilkårperiodeId: UUID? = null,
        status: Vilkårstatus = Vilkårstatus.NY,
    ): GeneriskVilkårperiode<MålgruppeFaktaOgVurdering> =
        GeneriskVilkårperiode(
            behandlingId = behandlingId,
            resultat = resultat,
            slettetKommentar = slettetKommentar,
            forrigeVilkårperiodeId = forrigeVilkårperiodeId,
            status = status,
            fom = fom,
            tom = tom,
            type = faktaOgVurdering.type.vilkårperiodeType,
            begrunnelse = begrunnelse,
            faktaOgVurdering = faktaOgVurdering,
            gitVersjon = Applikasjonsversjon.versjon,
        )

    fun vurderingFaktaEtterlevelseAldersvilkår(fødselsdato: LocalDate = LocalDate.of(2000, 1, 1)) =
        AldersvilkårVurdering
            .VurderingFaktaEtterlevelseAldersvilkår(
                fødselsdato = fødselsdato,
            )

    fun faktaOgVurderingMålgruppe(
        type: MålgruppeType = MålgruppeType.AAP,
        medlemskap: VurderingMedlemskap = vurderingMedlemskap(),
        dekketAvAnnetRegelverk: VurderingDekketAvAnnetRegelverk = vurderingDekketAvAnnetRegelverk(),
        aldersvilkår: VurderingAldersVilkår = vurderingAldersVilkår(),
        mottarSykepengerForFulltidsstilling: VurderingMottarSykepengerForFulltidsstilling = vurderingMottarSykepengerForFulltidsstilling(),
    ): MålgruppeFaktaOgVurdering =
        when (type) {
            MålgruppeType.ARBEIDSSØKER -> ArbeidssøkerFlyttingTsr()
            MålgruppeType.INGEN_MÅLGRUPPE -> IngenMålgruppePassAvBarn
            MålgruppeType.SYKEPENGER_100_PROSENT -> SykepengerPassAvBarn
            MålgruppeType.OMSTILLINGSSTØNAD ->
                OmstillingsstønadPassAvBarn(
                    vurderinger =
                        VurderingOmstillingsstønad(
                            medlemskap = medlemskap,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.OVERGANGSSTØNAD -> OvergangssstønadPassAvBarn
            MålgruppeType.OPPHØRT_OMSTILLINGSSTØNAD -> OpphørtOmstillingsstønadFlyttingTso
            MålgruppeType.OPPHØRT_OVERGANGSSTØNAD -> OpphørtOvergangsstønadFlyttingTso
            MålgruppeType.AAP ->
                AAPPassAvBarn(
                    vurderinger =
                        VurderingAAP(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.UFØRETRYGD ->
                UføretrygdPassAvBarn(
                    vurderinger =
                        VurderingUføretrygd(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            medlemskap = medlemskap,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.NEDSATT_ARBEIDSEVNE ->
                NedsattArbeidsevnePassAvBarn(
                    vurderinger =
                        VurderingNedsattArbeidsevne(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            medlemskap = medlemskap,
                            aldersvilkår = aldersvilkår,
                            mottarSykepengerForFulltidsstilling = mottarSykepengerForFulltidsstilling,
                        ),
                )

            MålgruppeType.AKTIVITETSPENGER ->
                AktivitetspengerPassAvBarn(
                    vurderinger =
                        VurderingAktivitetspenger(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.DAGPENGER -> DagpengerDagligReiseTsr()
            MålgruppeType.TILTAKSPENGER -> TiltakspengerDagligReiseTsr()
            MålgruppeType.UNGDOMSPROGRAMMET -> UngdomsprogrammetDagligReiseTsr()
            MålgruppeType.KVALIFISERINGSSTØNAD -> KvalifiseringsstønadDagligReiseTsr()
            MålgruppeType.INNSATT_I_FENGSEL -> InnsattIFengselDagligReiseTsr()
        }

    fun faktaOgVurderingMålgruppeLæremidler(
        type: MålgruppeType = MålgruppeType.AAP,
        medlemskap: VurderingMedlemskap = vurderingMedlemskap(),
        dekketAvAnnetRegelverk: VurderingDekketAvAnnetRegelverk = vurderingDekketAvAnnetRegelverk(),
        aldersvilkår: VurderingAldersVilkår = vurderingAldersVilkår(),
    ): MålgruppeFaktaOgVurdering =
        when (type) {
            MålgruppeType.ARBEIDSSØKER -> error("Arbeidssøker støttes kun for flytting TSR")
            MålgruppeType.INGEN_MÅLGRUPPE -> IngenMålgruppeLæremidler
            MålgruppeType.SYKEPENGER_100_PROSENT -> SykepengerLæremidler
            MålgruppeType.OMSTILLINGSSTØNAD ->
                OmstillingsstønadLæremidler(
                    vurderinger =
                        VurderingOmstillingsstønad(
                            medlemskap = medlemskap,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.OVERGANGSSTØNAD -> OvergangssstønadLæremidler
            MålgruppeType.OPPHØRT_OMSTILLINGSSTØNAD,
            MålgruppeType.OPPHØRT_OVERGANGSSTØNAD,
            -> error("Opphørt stønad støttes kun for flytting TSO")
            MålgruppeType.AAP ->
                AAPLæremidler(
                    vurderinger =
                        VurderingAAPLæremidler(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.UFØRETRYGD ->
                UføretrygdLæremidler(
                    vurderinger =
                        VurderingUføretrygdLæremidler(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            medlemskap = medlemskap,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.NEDSATT_ARBEIDSEVNE ->
                NedsattArbeidsevneLæremidler(
                    vurderinger =
                        VurderingNedsattArbeidsevneLæremidler(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            medlemskap = medlemskap,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.AKTIVITETSPENGER ->
                AktivitetspengerLæremidler(
                    vurderinger =
                        VurderingAktivitetspengerLæremidler(
                            dekketAvAnnetRegelverk = dekketAvAnnetRegelverk,
                            aldersvilkår = aldersvilkår,
                        ),
                )

            MålgruppeType.DAGPENGER -> DagpengerDagligReiseTsr()
            MålgruppeType.TILTAKSPENGER -> TiltakspengerDagligReiseTsr()
            MålgruppeType.UNGDOMSPROGRAMMET -> UngdomsprogrammetDagligReiseTsr()
            MålgruppeType.KVALIFISERINGSSTØNAD -> KvalifiseringsstønadDagligReiseTsr()
            MålgruppeType.INNSATT_I_FENGSEL -> InnsattIFengselDagligReiseTsr()
        }

    fun faktaOgVurderingerMålgruppeDto() =
        FaktaOgSvarMålgruppeDto(
            svarMedlemskap = null,
            svarUtgifterDekketAvAnnetRegelverk = SvarJaNei.NEI,
            svarLønnet = SvarJaNei.NEI,
        )

    fun aktivitet(
        behandlingId: BehandlingId = BehandlingId.random(),
        fom: LocalDate = LocalDate.now(),
        tom: LocalDate = LocalDate.now().plusDays(5),
        faktaOgVurdering: AktivitetFaktaOgVurdering = faktaOgVurderingAktivitetPassAvBarn(),
        begrunnelse: String? = null,
        resultat: ResultatVilkårperiode = faktaOgVurdering.utledResultat(),
        slettetKommentar: String? = null,
        status: Vilkårstatus = Vilkårstatus.NY,
        kildeId: String? = null,
        tiltaksvariant: TypeAktivitet? = null,
    ) = GeneriskVilkårperiode(
        behandlingId = behandlingId,
        resultat = resultat,
        slettetKommentar = slettetKommentar,
        status = status,
        fom = fom,
        tom = tom,
        type = faktaOgVurdering.type.vilkårperiodeType,
        tiltaksvariant = tiltaksvariant,
        begrunnelse = begrunnelse,
        faktaOgVurdering = faktaOgVurdering,
        kildeId = kildeId,
        gitVersjon = Applikasjonsversjon.versjon,
    )

    fun faktaOgVurderingAktivitetPassAvBarn(
        type: AktivitetType = AktivitetType.TILTAK,
        aktivitetsdager: Int? = 5,
        lønnet: VurderingLønnet = vurderingLønnet(),
    ): AktivitetFaktaOgVurdering =
        when (type) {
            AktivitetType.TILTAK ->
                TiltakPassAvBarn(
                    vurderinger =
                        VurderingTiltakPassAvBarn(
                            lønnet = lønnet,
                        ),
                    fakta = FaktaAktivitetPassAvBarn(aktivitetsdager = aktivitetsdager!!),
                )

            AktivitetType.UTDANNING ->
                UtdanningPassAvBarn(
                    fakta = FaktaAktivitetPassAvBarn(aktivitetsdager = aktivitetsdager!!),
                )

            AktivitetType.REELL_ARBEIDSSØKER ->
                ReellArbeidsøkerPassAvBarn(
                    fakta = FaktaAktivitetPassAvBarn(aktivitetsdager = aktivitetsdager!!),
                )

            AktivitetType.INGEN_AKTIVITET -> IngenAktivitetPassAvBarn
        }

    fun faktaOgVurderingAktivitetLæremidler(
        type: AktivitetType = AktivitetType.TILTAK,
        prosent: Int = 80,
        studienivå: Studienivå = Studienivå.HØYERE_UTDANNING,
        harUtgifter: VurderingHarUtgifter = vurderingHarUtgifter(),
        harRettTilUtstyrsstipend: VurderingHarRettTilUtstyrsstipend = vurderingHarRettTilUtstyrsstipend(),
    ): AktivitetFaktaOgVurdering =
        when (type) {
            AktivitetType.TILTAK ->
                TiltakLæremidler(
                    vurderinger =
                        VurderingTiltakLæremidler(
                            harUtgifter = harUtgifter,
                            harRettTilUtstyrsstipend = harRettTilUtstyrsstipend,
                        ),
                    fakta = FaktaAktivitetLæremidler(prosent, studienivå),
                )

            AktivitetType.UTDANNING ->
                UtdanningLæremidler(
                    fakta = FaktaAktivitetLæremidler(prosent, studienivå),
                    vurderinger =
                        VurderingerUtdanningLæremidler(
                            harUtgifter = harUtgifter,
                            harRettTilUtstyrsstipend = harRettTilUtstyrsstipend,
                        ),
                )

            AktivitetType.INGEN_AKTIVITET -> IngenAktivitetLæremidler
            else -> {
                throw IllegalArgumentException("$type er ikke en gyldig aktivitetstype for læremidler")
            }
        }

    fun faktaOgVurderingAktivitetBoutgifter(
        type: AktivitetType = AktivitetType.TILTAK,
        lønnet: VurderingLønnet = vurderingLønnet(),
    ): AktivitetFaktaOgVurdering =
        when (type) {
            AktivitetType.TILTAK ->
                TiltakBoutgifter(
                    vurderinger =
                        VurderingTiltakBoutgifter(
                            lønnet = lønnet,
                        ),
                )

            AktivitetType.UTDANNING -> UtdanningBoutgifter

            AktivitetType.INGEN_AKTIVITET -> IngenAktivitetBoutgifter

            else -> {
                throw IllegalArgumentException("$type er ikke en gyldig aktivitetstype for boutgifter")
            }
        }

    fun vurderingLønnet(svar: SvarJaNei? = SvarJaNei.NEI) = VurderingLønnet(svar = svar)

    fun vurderingHarRettTilUtstyrsstipend(svar: SvarJaNei? = SvarJaNei.NEI) = VurderingHarRettTilUtstyrsstipend(svar = svar)

    fun vurderingMedlemskap(svar: SvarJaNei? = SvarJaNei.JA_IMPLISITT) = VurderingMedlemskap(svar = svar)

    fun vurderingDekketAvAnnetRegelverk(svar: SvarJaNei? = SvarJaNei.NEI) = VurderingDekketAvAnnetRegelverk(svar = svar)

    fun vurderingHarUtgifter(svar: SvarJaNei? = SvarJaNei.JA) = VurderingHarUtgifter(svar = svar)

    fun vurderingAldersVilkår(svar: SvarJaNei = SvarJaNei.JA) =
        VurderingAldersVilkår(svar = svar, vurderingFaktaEtterlevelse = vurderingFaktaEtterlevelseAldersvilkår())

    fun vurderingMottarSykepengerForFulltidsstilling(svar: SvarJaNei? = SvarJaNei.NEI) =
        VurderingMottarSykepengerForFulltidsstilling(svar = svar)

    fun dummyVilkårperiodeMålgruppe(
        type: MålgruppeType = MålgruppeType.OMSTILLINGSSTØNAD,
        fom: LocalDate = LocalDate.now(),
        tom: LocalDate = LocalDate.now(),
        medlemskap: SvarJaNei? = null,
        dekkesAvAnnetRegelverk: SvarJaNei? = null,
        mottarSykepengerForFulltidsstilling: SvarJaNei? = null,
        begrunnelse: String? = null,
        behandlingId: BehandlingId = BehandlingId.random(),
    ) = LagreVilkårperiode(
        type = type,
        fom = fom,
        tom = tom,
        faktaOgSvar =
            FaktaOgSvarMålgruppeDto(
                svarMedlemskap = medlemskap,
                svarUtgifterDekketAvAnnetRegelverk = dekkesAvAnnetRegelverk,
                svarMottarSykepengerForFulltidsstilling = mottarSykepengerForFulltidsstilling,
            ),
        begrunnelse = begrunnelse,
        behandlingId = behandlingId,
    )

    val faktaOgSvarPassAvBarnDto =
        FaktaOgSvarAktivitetPassAvBarnDto(
            svarLønnet = SvarJaNei.NEI,
            aktivitetsdager = 5,
        )

    fun dummyVilkårperiodeAktivitet(
        type: AktivitetType = AktivitetType.TILTAK,
        fom: LocalDate = LocalDate.now(),
        tom: LocalDate = LocalDate.now(),
        begrunnelse: String? = null,
        behandlingId: BehandlingId = BehandlingId.random(),
        kildeId: String? = null,
        faktaOgSvar: FaktaOgSvarDto = faktaOgSvarPassAvBarnDto,
    ) = LagreVilkårperiode(
        type = type,
        fom = fom,
        tom = tom,
        faktaOgSvar = faktaOgSvar,
        kildeId = kildeId,
        begrunnelse = begrunnelse,
        behandlingId = behandlingId,
    )

    fun Vilkårperiode.medAktivitetsdager(aktivitetsdager: Int): Vilkårperiode {
        val fakta = faktaOgVurdering.fakta
        require(fakta is FaktaAktivitetPassAvBarn)
        val nyFakta = fakta.copy(aktivitetsdager = aktivitetsdager)

        return when (faktaOgVurdering) {
            is TiltakPassAvBarn ->
                withTypeOrThrow<TiltakPassAvBarn>()
                    .let { it.copy(faktaOgVurdering = it.faktaOgVurdering.copy(fakta = nyFakta)) }

            is UtdanningPassAvBarn ->
                withTypeOrThrow<UtdanningPassAvBarn>()
                    .let { it.copy(faktaOgVurdering = it.faktaOgVurdering.copy(fakta = nyFakta)) }

            is ReellArbeidsøkerPassAvBarn ->
                withTypeOrThrow<ReellArbeidsøkerPassAvBarn>()
                    .let { it.copy(faktaOgVurdering = it.faktaOgVurdering.copy(fakta = nyFakta)) }

            else -> error("Har ikke aktivitetsdager på type ${faktaOgVurdering::class}")
        }
    }

    fun Vilkårperiode.medLønnet(lønnet: VurderingLønnet): Vilkårperiode {
        val faktaOgVurdering1 = this.faktaOgVurdering
        return when (faktaOgVurdering1) {
            is TiltakPassAvBarn ->
                withTypeOrThrow<TiltakPassAvBarn>().copy(
                    faktaOgVurdering =
                        faktaOgVurdering1.copy(
                            vurderinger = faktaOgVurdering1.vurderinger.copy(lønnet = lønnet),
                        ),
                )

            else -> error("Har ikke mappet ${faktaOgVurdering1::class.simpleName}")
        }
    }

    fun Vilkårperiode.tilOppdatering() =
        LagreVilkårperiode(
            behandlingId = behandlingId,
            fom = fom,
            tom = tom,
            faktaOgSvar = faktaOgVurdering.tilFaktaOgSvarDto(),
            begrunnelse = begrunnelse,
            type = type,
        )

    fun faktaOgVurderingAktivitetDagligReiseTso(
        type: AktivitetType = AktivitetType.TILTAK,
        lønnet: VurderingLønnet = vurderingLønnet(),
        harUtgifter: VurderingHarUtgifter = vurderingHarUtgifter(),
    ): AktivitetFaktaOgVurdering =
        when (type) {
            AktivitetType.TILTAK ->
                TiltakDagligReiseTso(
                    vurderinger = VurderingTiltakDagligReiseTso(lønnet = lønnet, harUtgifter = harUtgifter),
                    fakta = FaktaAktivitetDagligReiseTso(aktivitetsdager = 3),
                )

            AktivitetType.UTDANNING ->
                UtdanningDagligReiseTso(
                    vurderinger =
                        VurderingUtdanningDagligReiseTso(
                            harUtgifter = harUtgifter,
                        ),
                    fakta = FaktaAktivitetDagligReiseTso(aktivitetsdager = 3),
                )

            AktivitetType.INGEN_AKTIVITET -> IngenAktivitetDagligReiseTso

            else -> {
                throw IllegalArgumentException("$type er ikke en gyldig aktivitetstype for daglig reise nay")
            }
        }

    fun faktaOgVurderingAktivitetDagligReiseTsr(
        type: AktivitetType = AktivitetType.TILTAK,
        harUtgifter: VurderingHarUtgifter = vurderingHarUtgifter(),
        aktivitetsdager: Int? = 3,
    ): AktivitetFaktaOgVurdering =
        when (type) {
            AktivitetType.TILTAK ->
                TiltakDagligReiseTsr(
                    vurderinger = VurderingTiltakDagligReiseTsr(harUtgifter = harUtgifter),
                    fakta = FaktaAktivitetDagligReiseTsr(aktivitetsdager = aktivitetsdager),
                )

            AktivitetType.INGEN_AKTIVITET -> IngenAktivitetDagligReiseTso

            else -> {
                throw IllegalArgumentException("$type er ikke en gyldig aktivitetstype for daglig reise tiltaksenheten")
            }
        }

    fun faktaOgVurderingAktivitetReiseTilSamlingTso(
        type: AktivitetType = AktivitetType.TILTAK,
        lønnet: VurderingLønnet = vurderingLønnet(),
    ): AktivitetFaktaOgVurdering =
        when (type) {
            AktivitetType.TILTAK ->
                TiltakReiseTilSamlingTso(
                    vurderinger = VurderingTiltakReiseTilSamlingTso(lønnet = lønnet),
                )

            AktivitetType.UTDANNING ->
                UtdanningReiseTilSamlingTso

            AktivitetType.INGEN_AKTIVITET -> IngenAktivitetReiseTilSamlingTso

            else -> {
                throw IllegalArgumentException("$type er ikke en gyldig aktivitetstype for daglig reise nay")
            }
        }

    fun faktaOgVurderingAktivitetReiseTilSamlingTsr(
        type: AktivitetType = AktivitetType.TILTAK,
        lønnet: VurderingLønnet = vurderingLønnet(),
    ): AktivitetFaktaOgVurdering =
        when (type) {
            AktivitetType.TILTAK ->
                TiltakReiseTilSamlingTso(
                    vurderinger = VurderingTiltakReiseTilSamlingTso(lønnet = lønnet),
                )

            AktivitetType.UTDANNING -> UtdanningReiseTilSamlingTsr

            else -> {
                throw IllegalArgumentException("$type er ikke en gyldig aktivitetstype for daglig reise nay")
            }
        }
}
