-- Siste vellykkede innhenting av bomstasjoner fra NVDB. Tabellen har én rad som erstattes ved hver daglige oppdatering.
CREATE TABLE nvdb_bomstasjoner
(
    id               VARCHAR PRIMARY KEY,
    bomstasjoner     JSONB        NOT NULL,
    hentet_tidspunkt TIMESTAMP(3) NOT NULL
);
