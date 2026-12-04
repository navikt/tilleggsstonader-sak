# ROAH-vilkår (reise ved oppstart, avslutning og hjemreise)

Les denne før du endrer koden i `vilkår/stønadsvilkår/reiseOppstartAvslutningHjemreise/` eller `vilkår/stønadsvilkår/regler/vilkår/roah/`. Domene og beslutninger: `tilleggsstonader-docs/docs/Saksbehandling/vilkår-roah.md`. Regler for frontend: `.github/instructions/vilkar-roah.instructions.md` i `tilleggsstonader-sak-frontend`.

## Hvor koden ligger

| Sti | Innhold |
|---|---|
| `vilkår/stønadsvilkår/reiseOppstartAvslutningHjemreise/` | Service, validering, mappere og DTO-er |
| `vilkår/stønadsvilkår/regler/vilkår/roah/` | Regeltrær, `ROAHRegelUtil`, `HjemreiseRegel` |
| `vilkår/vilkårperiode/VilkårperiodeService.kt` | `validerAktivitetIkkeReferertAvVilkår`, sperre mot å slette aktivitet |
| `vilkår/stønadsvilkår/VilkårService.kt` | `hentVilkår` med `medResultatFraParent()`, `kanSlettesFraFellesSletteEndepunkt` |

## Regler som ikke må brytes

- All validering av ROAH-vilkår skal ligge i `ROAHVilkårValideringUtil`. Hjelpefunksjonene er `internal`, så de kan enhetstestes uten database.
- Resultatet på reiser lagres aldri. Det utledes i `VilkårService.hentVilkår` via `medResultatFraParent()`. Kopiering og nullstilling bruker det lagrede resultatet med vilje.
- Ikke endre navnene på `@JsonSubTypes` i `VilkårFakta`. Lagret JSON avhenger av dem.
- Endringer i diskriminatorer eller struktur i ROAH-DTO-ene er breaking. Backend og frontend må deployes samtidig. Si fra om dette.
- `DELETE /api/vilkar` skal ikke åpnes for ROAH, daglig reise, reise til samling eller flytting.
- Nye fakta knyttet til en aktivitet skal implementere `KnyttetTilAktivitet`. Da gjelder sperren mot sletting automatisk.
- `parent_vilkar` har ingen fremmednøkkel. Bare sperrene i koden hindrer reiser uten paraply.
- Brukerfeil (400) skal ha tekst for saksbehandler, med ordlyden «perioden hvor bruker bor borte». Ikke bruk ordet «paraplyvilkår» i slike feil.
- Regelmotoren krever unike `RegelId`-er. Grener med samme spørsmål og ulikt utfall får hver sin id.

## Navn

- Bruk forkortelsen ROAH i nye klasser og filer.
- Pakkenavnet `reiseOppstartAvslutningHjemreise`, togglen og noen testhjelpere har fortsatt det lange navnet. Ikke rename dem som en bieffekt av en annen endring.
- `FaktaOffentligTransport`, `FaktaPrivatBil` og `FaktaUbestemtType` finnes også i `dagligReise` og `reiseTilSamling`. Sjekk importen.

## Testing

- Enhetstester: `./gradlew test --tests '*ROAHVilkårValideringUtilTest' --tests '*ParentVilkårResultatTest'`
- Integrasjonstester: `ROAHVilkårControllerTest`. Ikke bruk filteret `*ReiseOppstartAvslutningHjemreise*`, for det tar med mange integrasjonstester.
- Aktiviteter kan bare endres på steget for inngangsvilkår. I integrasjonstester må steget settes tilbake til `INNGANGSVILKÅR` før en aktivitet slettes.
- `RunCucumberTest` feiler alltid med testfilter («did not discover any tests»). Det er ikke en reell feil.
- Etter `SKRIV_TIL_FIL=true` på snapshot-testene: kjør `./gradlew spotlessApply`.
