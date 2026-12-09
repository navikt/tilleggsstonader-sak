-- Kjørelistebrev genereres ved behov. Bare metadata (begrunnelse) lagres.
ALTER TABLE kjoreliste_behandling_brev
    DROP COLUMN saksbehandler_html,
    DROP COLUMN pdf,
    DROP COLUMN saksbehandler_ident,
    DROP COLUMN saksbehandlersignatur,
    DROP COLUMN beslutter_ident,
    DROP COLUMN besluttersignatur;
