---
applyTo: "**/vilkår/**"
---

# Felles regler for vilkår

## JSON og DTO-er

- Ikke endre navnene på `@JsonSubTypes` i `VilkårFakta`. Lagret JSON avhenger av navnene.
- Ved inkompatible endringer i vilkårs-DTO-er må du avklare berørte frontend-kall og deployrekkefølge. Bevar kompatibilitet i overgangsperioden. Samtidig deploy er ikke tilstrekkelig. Vurder også hvordan endringer i lagret JSON påvirker eksisterende data, og om de krever migrering.

## Regler og aktiviteter

- Fakta som er knyttet til en aktivitet, skal implementere `KnyttetTilAktivitet`. Da gjelder sperren mot å slette aktiviteten automatisk.
- Bruk unike `RegelId`-er innen hvert regelsett. Duplikater overskriver hverandre når regelmotoren bygger oppslagskartet. Grener med samme spørsmål og ulikt utfall får hver sin id.

## Sletting

Ikke utvid `DELETE /api/vilkar` til ROAH, daglig reise, reise til samling eller flytting.
