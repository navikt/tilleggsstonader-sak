---
applyTo: "**/vilkår/stønadsvilkår/reiseOppstartAvslutningHjemreise/**,**/vilkår/stønadsvilkår/regler/vilkår/roah/**"
---

# ROAH-vilkår (reise ved oppstart, avslutning og hjemreise)

Les denne før du endrer kode i `vilkår/stønadsvilkår/reiseOppstartAvslutningHjemreise/` eller `vilkår/stønadsvilkår/regler/vilkår/roah/`. Domene og beslutninger: `tilleggsstonader-docs/docs/Saksbehandling/vilkår-roah.md` i teamets meta-repo.

Felles regler for alle vilkår står i [vilkar.instructions.md](vilkar.instructions.md).

## Domeneregler

- Legg ROAH-validering av aktivitet, overlapp, periodegrenser og sletting i domeneklassene `VilkårMidlertidigBosted` og `VilkårReise`.
- Reisens resultat utledes fra paraplyvilkåret med `medParaplyvilkåretsResultat`. `VilkårROAHMapper` lagrer reisens egen vurdering, ikke det utledede resultatet.
- `parent_vilkar` har ingen fremmednøkkel. Kodekontroller hindrer reiser uten paraplyvilkår.
- Brukerfeil (400) skal ha tekst for saksbehandler med ordlyden «perioden hvor bruker bor borte». Ikke bruk «paraplyvilkår» i slike feilmeldinger.

## Navn og import

- Bruk forkortelsen ROAH i nye klassenavn og filnavn.
- Behold det lange pakkenavnet `reiseOppstartAvslutningHjemreise`, togglen og eksisterende testhjelpere.
- `FaktaOffentligTransport`, `FaktaPrivatBil` og `FaktaUbestemtType` finnes også i `dagligReise` og `reiseTilSamling`. Kontroller at importen peker på riktig klasse.

## Testing

- Enhetstester: `./gradlew test --tests '*VilkårMidlertidigBostedTest' --tests '*VilkårReiseTest' --tests '*VilkårROAHMapperTest'`.