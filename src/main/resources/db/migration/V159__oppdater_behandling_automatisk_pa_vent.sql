UPDATE sett_pa_vent AS spv
SET arsaker = ARRAY['ANNEN_BEHANDLING']::varchar[],
     endret_av = 'VL',
     endret_tid = LOCALTIMESTAMP
FROM behandling AS b
WHERE b.id = spv.behandling_id
  AND b.status = 'SATT_PÅ_VENT'
  AND spv.aktiv = TRUE
  AND spv.arsaker = ARRAY['ANNET']:: varchar []
  AND spv.kommentar = 'Behandlingen er automatisk satt på vent grunnet det finnes en aktiv behandling på saken'
  AND EXISTS (
    SELECT 1
    FROM behandling AS annen
    WHERE annen.fagsak_id = b.fagsak_id
  AND annen.id <> b.id
  AND annen.status NOT IN ('FERDIGSTILT'
    , 'SATT_PÅ_VENT')
    );