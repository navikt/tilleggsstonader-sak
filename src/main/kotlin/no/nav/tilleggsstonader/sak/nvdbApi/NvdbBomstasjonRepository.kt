package no.nav.tilleggsstonader.sak.nvdbApi

import no.nav.tilleggsstonader.kontrakter.felles.JsonMapperProvider.jsonMapper
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.module.kotlin.readValue
import java.time.LocalDateTime

data class LagredeBomstasjoner(
    val bomstasjoner: List<NvdbBomstasjon>,
    val hentetTidspunkt: LocalDateTime,
)

@Repository
class NvdbBomstasjonRepository(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
) {
    fun lagre(
        bomstasjoner: List<NvdbBomstasjon>,
        hentetTidspunkt: LocalDateTime,
    ) {
        jdbcTemplate.update(
            """
            INSERT INTO nvdb_bomstasjoner (id, bomstasjoner, hentet_tidspunkt)
            VALUES (:id, CAST(:bomstasjoner AS jsonb), :hentetTidspunkt)
            ON CONFLICT (id) DO UPDATE
                SET bomstasjoner     = EXCLUDED.bomstasjoner,
                    hentet_tidspunkt = EXCLUDED.hentet_tidspunkt
            """.trimIndent(),
            mapOf(
                "id" to RAD_ID,
                "bomstasjoner" to jsonMapper.writeValueAsString(bomstasjoner),
                "hentetTidspunkt" to hentetTidspunkt,
            ),
        )
    }

    fun hent(): LagredeBomstasjoner? =
        jdbcTemplate
            .query(
                "SELECT bomstasjoner, hentet_tidspunkt FROM nvdb_bomstasjoner WHERE id = :id",
                mapOf("id" to RAD_ID),
            ) { rs, _ ->
                LagredeBomstasjoner(
                    bomstasjoner = jsonMapper.readValue<List<NvdbBomstasjon>>(rs.getString("bomstasjoner")),
                    hentetTidspunkt = rs.getTimestamp("hentet_tidspunkt").toLocalDateTime(),
                )
            }.singleOrNull()

    fun hentHentetTidspunkt(): LocalDateTime? =
        jdbcTemplate
            .query(
                "SELECT hentet_tidspunkt FROM nvdb_bomstasjoner WHERE id = :id",
                mapOf("id" to RAD_ID),
            ) { rs, _ -> rs.getTimestamp("hentet_tidspunkt").toLocalDateTime() }
            .singleOrNull()

    companion object {
        private const val RAD_ID = "bomstasjoner"
    }
}
