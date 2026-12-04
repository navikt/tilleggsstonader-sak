ALTER TABLE kjoreliste_behandling_brev
    ADD COLUMN saksbehandlersignatur VARCHAR,
    ADD COLUMN beslutter_ident       VARCHAR,
    ADD COLUMN besluttersignatur     VARCHAR;
