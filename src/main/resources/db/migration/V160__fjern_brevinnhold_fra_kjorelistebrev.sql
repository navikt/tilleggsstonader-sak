-- Stopp gamle pod-er før Flyway kjører denne migreringen.
-- Ved rollback må du gjenopprette kolonnene og verdiene fra backup før du starter gamle pod-er.
ALTER TABLE kjoreliste_behandling_brev
    DROP COLUMN saksbehandler_html,
    DROP COLUMN pdf,
    DROP COLUMN saksbehandler_ident;
