package no.nav.tilleggsstonader.sak.opplysninger.grunnlag

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.barn.BarnService
import no.nav.tilleggsstonader.sak.behandling.domain.Behandling
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.felles.domain.FaktaGrunnlagId
import no.nav.tilleggsstonader.sak.felles.domain.gjelderBarn
import no.nav.tilleggsstonader.sak.infrastruktur.database.AdvisoryLockService
import no.nav.tilleggsstonader.sak.opplysninger.arena.ArenaService
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.FaktaGrunnlagUtil.ofType
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.FaktaGrunnlagUtil.singleOfType
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.FaktaGrunnlagUtil.withTypeOrThrow
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.BehandlingsinformasjonAnnenForelder
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagArenaVedtak
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagBarnAndreForeldreSaksinformasjon
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagBarnAndreForeldreSaksinformasjonMapper
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagData
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.FaktaGrunnlagPersonopplysninger
import no.nav.tilleggsstonader.sak.opplysninger.grunnlag.faktagrunnlag.TypeFaktaGrunnlag
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.Familierelasjonsrolle
import no.nav.tilleggsstonader.sak.opplysninger.pdl.dto.PdlBarn
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelseService
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørPassAvBarn
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class FaktaGrunnlagService(
    private val behandlingService: BehandlingService,
    private val fagsakService: FagsakService,
    private val faktaGrunnlagRepository: FaktaGrunnlagRepository,
    private val barnService: BarnService,
    private val personService: PersonService,
    private val vedtakService: VedtakService,
    private val arenaService: ArenaService,
    private val advisoryLockService: AdvisoryLockService,
    private val ytelseService: YtelseService,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun opprettGrunnlagHvisDetIkkeEksisterer(behandlingId: BehandlingId): FaktaGrunnlagOpprettResultat =
        advisoryLockService.lockForTransaction(behandlingId) {
            if (faktaGrunnlagRepository.existsByBehandlingId(behandlingId)) {
                FaktaGrunnlagOpprettResultat.IkkeOpprettet
            } else {
                opprettGrunnlag(behandlingId)
                FaktaGrunnlagOpprettResultat.Opprettet
            }
        }

    @Transactional
    fun slettOgOpprettNyttGrunnlag(behandlingId: BehandlingId): FaktaGrunnlagOpprettResultat {
        advisoryLockService.lockForTransaction(behandlingId) {
            faktaGrunnlagRepository.deleteAllByBehandlingId(behandlingId)
            opprettGrunnlag(behandlingId)
        }
        return FaktaGrunnlagOpprettResultat.Opprettet
    }

    private fun opprettGrunnlag(behandlingId: BehandlingId) {
        logger.info("Oppretter faktaGrunnlag for behandling=$behandlingId")

        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        opprettGrunnlagPersonopplysninger(behandling)
        opprettGrunnlagBarnAnnenForelder(behandling)
        opprettGrunnlagArenaVedtak(behandling)
    }

    fun kopierGrunnlagsdataFraForrigeIverksatteBehandling(behandlingId: BehandlingId) {
        val behandling = behandlingService.hentBehandling(behandlingId)
        feilHvis(behandling.forrigeIverksatteBehandlingId == null) {
            "Kan ikke kopiere faktagrunnlag da det ikke finnes en forrige iverksatte behandling"
        }
        faktaGrunnlagRepository.insertAll(
            faktaGrunnlagRepository
                .findByBehandlingId(behandling.forrigeIverksatteBehandlingId)
                .map { faktaGrunnlag ->
                    faktaGrunnlag.copy(
                        id = FaktaGrunnlagId.random(),
                        behandlingId = behandlingId,
                    )
                },
        )
    }

    fun hentGrunnlagsdata(behandlingId: BehandlingId): Grunnlag {
        val typer =
            listOf(
                TypeFaktaGrunnlag.PERSONOPPLYSNINGER,
                TypeFaktaGrunnlag.ARENA_VEDTAK_TOM,
                TypeFaktaGrunnlag.BARN_ANDRE_FORELDRE_SAKSINFORMASJON,
            )
        val grunnlag = hentGrunnlag(behandlingId, typer)
        return Grunnlag(
            personopplysninger = grunnlag.singleOfType<FaktaGrunnlagPersonopplysninger>().data,
            arenaVedtak = grunnlag.singleOfType<FaktaGrunnlagArenaVedtak>().data,
            saksinformasjonAndreForeldre = grunnlag.ofType<FaktaGrunnlagBarnAndreForeldreSaksinformasjon>(),
        )
    }

    private final inline fun <reified TYPE : FaktaGrunnlagData> hentGrunnlag(
        behandlingId: BehandlingId,
    ): List<GeneriskFaktaGrunnlag<TYPE>> =
        hentGrunnlag(behandlingId, TypeFaktaGrunnlag.finnType(TYPE::class))
            .map { faktaGrunnlag -> faktaGrunnlag.withTypeOrThrow<TYPE>() }

    fun hentPersonopplysningerGrunnlag(behandlingId: BehandlingId) = hentGrunnlag<FaktaGrunnlagPersonopplysninger>(behandlingId).single()

    fun hentFaktaGrunnlagBarnAndreForeldre(behandlingId: BehandlingId) =
        hentGrunnlag<FaktaGrunnlagBarnAndreForeldreSaksinformasjon>(behandlingId).single()

    fun hentGrunnlag(
        behandlingId: BehandlingId,
        type: TypeFaktaGrunnlag,
    ): List<GeneriskFaktaGrunnlag<out FaktaGrunnlagData>> = faktaGrunnlagRepository.findByBehandlingIdAndType(behandlingId, type)

    fun hentGrunnlag(
        behandlingId: BehandlingId,
        typer: List<TypeFaktaGrunnlag>,
    ): List<GeneriskFaktaGrunnlag<out FaktaGrunnlagData>> = faktaGrunnlagRepository.findByBehandlingIdAndTypeIn(behandlingId, typer)

    private fun opprettGrunnlagPersonopplysninger(behandling: Saksbehandling) {
        val person = hentPerson(behandling)
        val behandlingBarn = barnService.finnBarnPåBehandling(behandling.id)
        lagreFaktaGrunnlag(
            behandling.id,
            FaktaGrunnlagPersonopplysninger.fraSøkerMedBarn(person, behandlingBarn),
        )
    }

    private fun hentPerson(behandling: Saksbehandling) =
        when (behandling.stønadstype.gjelderBarn()) {
            true -> personService.hentPersonMedBarn(behandling.ident)
            false -> personService.hentPersonUtenBarn(behandling.ident)
        }

    private fun opprettGrunnlagBarnAnnenForelder(behandling: Saksbehandling) {
        if (behandling.stønadstype != Stønadstype.BARNETILSYN) {
            return
        }
        val barnIdenter = barnService.finnBarnPåBehandling(behandling.id).map { it.ident }.toSet()

        val barnAnnenForelder = finnAnnenForelderTilBarn(barnIdenter, behandling)

        val behandlingsinformasjonAnnenForelder = finnBehandlingsinformasjonAnnenForelder(barnAnnenForelder)
        val oppslagsdato = LocalDate.now()
        val barnetilsynEF =
            barnAnnenForelder.values.flatten().toSet().associateWith { ident ->
                ytelseService.hentBarnetilsynEF(
                    ident = ident,
                    behandlingId = behandling.id,
                    fom = oppslagsdato.minusYears(3),
                    tom = oppslagsdato.plusYears(1),
                )
            }

        faktaGrunnlagRepository.insertAll(
            FaktaGrunnlagBarnAndreForeldreSaksinformasjonMapper.mapBarnAndreForeldreSaksinformasjon(
                behandlingId = behandling.id,
                barnAnnenForelder = barnAnnenForelder,
                behandlingsinformasjonAnnenForelder = behandlingsinformasjonAnnenForelder,
                barnetilsynEF = barnetilsynEF,
            ),
        )
    }

    private fun opprettGrunnlagArenaVedtak(behandling: Saksbehandling) {
        val statusArena = arenaService.hentStatus(behandling.ident, behandling.stønadstype)
        val vedtakArena = FaktaGrunnlagArenaVedtak.map(statusArena, behandling.stønadstype)
        lagreFaktaGrunnlag(behandling.id, vedtakArena)
    }

    private fun lagreFaktaGrunnlag(
        behandlingId: BehandlingId,
        data: FaktaGrunnlagData,
    ) {
        val grunnlag =
            GeneriskFaktaGrunnlag(
                behandlingId = behandlingId,
                data = data,
                typeId = null,
            )
        faktaGrunnlagRepository.insert(grunnlag)
    }

    private fun finnBehandlingsinformasjonAnnenForelder(barnAnnenForelder: Map<String, List<String>>) =
        fagsakService
            .finnFagsaker(barnAnnenForelder.values.flatten().toSet())
            .filter { it.stønadstype == Stønadstype.BARNETILSYN }
            .map { fagsak ->
                val iverksattBehandling = behandlingService.finnSisteIverksatteBehandling(fagsak.id)
                BehandlingsinformasjonAnnenForelder(
                    identForelder = fagsak.hentAktivIdent(),
                    finnesIkkeFerdigstiltBehandling = behandlingService.finnesIkkeFerdigstiltBehandling(fagsak.id),
                    iverksattBehandling = iverksattBehandling?.iverksattBehandlingAnnenForelder(),
                )
            }

    private fun Behandling.iverksattBehandlingAnnenForelder(): BehandlingsinformasjonAnnenForelder.IverksattBehandlingForelder {
        val vedtak = vedtakService.hentVedtak<InnvilgelseEllerOpphørPassAvBarn>(this.id)
        return BehandlingsinformasjonAnnenForelder.IverksattBehandlingForelder(
            barnFraTidligereVedtak = barnService.finnBarnPåFagsak(fagsakId).associate { it.id to it.ident },
            tidligereVedtak = vedtak.data,
        )
    }

    private fun finnAnnenForelderTilBarn(
        barnIdenter: Set<String>,
        behandling: Saksbehandling,
    ): Map<String, List<String>> =
        personService
            .hentBarn(barnIdenter.toList())
            .map { (barnIdent, barn) -> barnIdent to identerAndreForeldre(barn, behandling) }
            .toMap()

    private fun identerAndreForeldre(
        barn: PdlBarn,
        behandling: Saksbehandling,
    ) = barn.forelderBarnRelasjon
        .filter { relasjon -> relasjon.minRolleForPerson == Familierelasjonsrolle.BARN }
        .filter { relasjon -> relasjon.relatertPersonsIdent != behandling.ident }
        .mapNotNull { relasjon -> relasjon.relatertPersonsIdent }
}
