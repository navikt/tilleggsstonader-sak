package no.nav.tilleggsstonader.sak.opplysninger.pdl

import no.nav.tilleggsstonader.kontrakter.pdl.GeografiskTilknytningDto
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlAnnenForelder
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlBarn
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlIdenter
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlPersonKort
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlSøker

/**
 * Interface slik at @Retryable i [PdlClientImpl] ikke proxyer MockK-mocken av PdlClient i testene.
 */
interface PdlClient {
    fun hentSøker(personIdent: String): PdlSøker

    fun hentBarn(barnIdenter: List<String>): Map<String, PdlBarn>

    fun hentAndreForeldre(personIdenter: List<String>): Map<String, PdlAnnenForelder>

    fun hentPersonKortBolk(personIdenter: List<String>): Map<String, PdlPersonKort>

    /**
     * @param ident Ident til personen, samme hvilke type (Folkeregisterident, aktørid eller npid)
     * @return liste med personidenter (Folkeregisterident, aktørid eller npid)
     */
    fun hentPersonidenterMedSystemContext(ident: String): PdlIdenter

    fun hentPersonidenterMedSluttbrukerSinContext(ident: String): PdlIdenter

    fun hentGeografiskTilknytning(ident: String): GeografiskTilknytningDto?
}
