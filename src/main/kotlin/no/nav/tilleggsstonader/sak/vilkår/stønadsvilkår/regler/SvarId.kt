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

    // PASS_BARN
    FORSØRGER_HAR_LANGVARIG_ELLER_UREGELMESSIG_ARBEIDSTID(
        "Ja, tiltak/utdanningssted har dokumentert at søker er borte fra hjemmet utover vanlig arbeidstid",
    ),
    TRENGER_MER_TILSYN_ENN_JEVNALDRENDE("Ja, legeerklæring viser at barnet har behov for vesentlig mer pleie/tilsyn"),
}
