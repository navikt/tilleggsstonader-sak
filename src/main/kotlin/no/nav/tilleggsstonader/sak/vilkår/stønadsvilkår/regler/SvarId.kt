package no.nav.tilleggsstonader.sak.vilkår.stønadsvilkår.regler

enum class SvarId(
    val beskrivelse: String,
) {
    // Felles
    JA("Ja"),
    NEI("Nei"),

    // FLYTTING
    FLYTTEBYRÅ("Flyttebyrå"),
    FLYTTER_SELV("Flytter selv"),

    // TSO
    FLYTTING_VED_OPPSTART_ELLER_AVSLUTNING_AV_TILTAK_ELLER_UTDANNING(
        "Flytting ved oppstart eller avslutning av tiltak eller utdanning",
    ),
    FLYTTER_TIL_AKTIVITETSSTED("Ja, flytter til aktivitetssted"),
    FLYTTER_TIL_HJEMSTED("Ja, flytter til hjemsted"),
    ARBEID_ETTER_GJENNOMFØRT_AKTIVITET("Flytting i forbindelse med arbeid etter gjennomført tiltak eller utdanning"),
    ENSLIG_FORSØRGER_ELLER_GJENLEVENDE_STARTER_I_ARBEID(
        "Enslig forsørger eller gjenlevende som flytter fra hjemstedet for å starte i arbeid",
    ),

    // TSR
    JA_IKKE_TILSTREKKELIG_ORIENTERING(
        "Ja, bruker har ikke fått tilstrekkelig orientering fra Nav om muligheten til å søke om flyttestønad og fristen for å fremsette krav",
    ),
    JA_FRA_ANNET_LAND_ARBEID_I_NORGE(
        "Ja, bruker er formidlet av Nav fra et annet land til arbeid i Norge, og har flyttet for å begynne i arbeidet",
    ),
    NEI_INGEN_UNNTAK("Nei, foreligger ingen unntak"),

    // REISE_ARBEID
    JA_MANGLENDE_ORIENTERING_OM_REISESTØNAD(
        "Ja, bruker har ikke fått tilstrekkelig orientering fra Nav om muligheten til å få stønad til reisen",
    ),
    JA_FORMIDLET_FRA_UTLANDET_TIL_ARBEID_I_NORGE(
        "Ja, bruker er formidlet av Nav fra et annet land til arbeid i Norge og skal tiltre på et nytt arbeidssted",
    ),
    INNKALLING_TIL_NAV_FOR_OPPFØLGING("Innkalling til Nav for oppfølging for å komme i arbeid"),
    JOBBINTERVJU_ANNET_STED_ENN_BOSTEDET("Jobbintervju et annet sted enn bostedet"),
    TILTREDELSE_PÅ_NYTT_ARBEIDSSTED("Tiltredelse på nytt arbeidssted"),
    ANNET_REISEFORMÅL("Annet"),

    // PASS_BARN
    FORSØRGER_HAR_LANGVARIG_ELLER_UREGELMESSIG_ARBEIDSTID(
        "Ja, tiltak/utdanningssted har dokumentert at søker er borte fra hjemmet utover vanlig arbeidstid",
    ),
    TRENGER_MER_TILSYN_ENN_JEVNALDRENDE("Ja, legeerklæring viser at barnet har behov for vesentlig mer pleie/tilsyn"),
}
