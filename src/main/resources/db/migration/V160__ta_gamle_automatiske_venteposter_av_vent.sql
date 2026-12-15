-- Rollback krever at taskprosesseringen stoppes. Finn taskene via callId=V160-* i metadata.
-- Før taskene er kjørt: slett tilhørende task_logg og task, og gjenopprett ventepostene fra backup.
-- Etter kjøring må behandlinger og oppgaver følges opp manuelt. Ikke endre årsak alene.
WITH oppdaterte_venteposter AS (
    UPDATE sett_pa_vent AS spv
    SET arsaker = ARRAY['ANNEN_BEHANDLING']::varchar[],
        endret_av = 'VL',
        endret_tid = LOCALTIMESTAMP
    FROM behandling AS b
    WHERE b.id = spv.behandling_id
      AND b.status = 'SATT_PÅ_VENT'
      AND spv.aktiv = TRUE
      AND spv.arsaker = ARRAY['ANNET']::varchar[]
      AND spv.kommentar = 'Behandlingen er automatisk satt på vent grunnet det finnes en aktiv behandling på saken'
      AND NOT EXISTS (
          SELECT 1
          FROM behandling AS annen
          WHERE annen.fagsak_id = b.fagsak_id
            AND annen.status NOT IN ('FERDIGSTILT', 'SATT_PÅ_VENT')
      )
    RETURNING b.fagsak_id
),
opprettede_tasker AS (
    -- En eksisterende task skal gi feil og rollback, ikke hindre en nødvendig kjøring uten varsel.
    INSERT INTO task (payload, status, versjon, opprettet_tid, type, metadata, trigger_tid)
    SELECT DISTINCT fagsak_id::text,
                    'UBEHANDLET',
                    1,
                    LOCALTIMESTAMP,
                    'taAvVentBehandling',
                    'callId=V160-' || fagsak_id::text || E'\nfagsakId=' || fagsak_id::text || E'\n',
                    LOCALTIMESTAMP
    FROM oppdaterte_venteposter
    RETURNING id
)
INSERT INTO task_logg (task_id, type, node, opprettet_tid, endret_av)
SELECT id, 'UBEHANDLET', 'flyway', LOCALTIMESTAMP, 'VL'
FROM opprettede_tasker;
