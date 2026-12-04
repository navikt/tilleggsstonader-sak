package no.nav.tilleggsstonader.sak.vilkår.vilkårperiode

import no.nav.tilleggsstonader.kontrakter.dokarkiv.Sak
import no.nav.tilleggsstonader.kontrakter.ytelse.YtelsePeriode
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvisIkke
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingType
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.fagsak.FagsakService
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.repository.findByIdOrThrow
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.BehandlerRolle
import no.nav.tilleggsstonader.sak.opplysninger.aktivitet.RegisterAktivitetService
import no.nav.tilleggsstonader.sak.opplysninger.søknad.SøknadService
import no.nav.tilleggsstonader.sak.opplysninger.ytelse.YtelseService
import no.nav.tilleggsstonader.sak.tilgang.TilgangService
import no.nav.tilleggsstonader.sak.util.tilFørsteDagIMåneden
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.domain.Vilkårperioder
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.GrunnlagAktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.GrunnlagYtelse
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.HentetInformasjon
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.PeriodeGrunnlagYtelse
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.RegisterAktivitet
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.SlåSammenPeriodeGrunnlagYtelseUtil.slåSammenOverlappendeEllerPåfølgende
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.VilkårperioderGrunnlag
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.VilkårperioderGrunnlagDomain
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.VilkårperioderGrunnlagRepository
import no.nav.tilleggsstonader.sak.vilkår.vilkårperiode.grunnlag.tilYtelseSubtype
import org.slf4j.LoggerFactory
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

@Service
class VilkårperiodeGrunnlagService(
    private val behandlingService: BehandlingService,
    private val vilkårperioderGrunnlagRepository: VilkårperioderGrunnlagRepository,
    private val registerAktivitetService: RegisterAktivitetService,
    private val ytelseService: YtelseService,
    private val søknadService: SøknadService,
    private val tilgangService: TilgangService,
    private val fagsakService: FagsakService,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun oppdaterGrunnlag(
        behandlingId: BehandlingId,
        hentGrunnlagFom: LocalDate? = null,
    ) {
        val behandling = behandlingService.hentBehandling(behandlingId)
        feilHvis(behandling.status.behandlingErLåstForVidereRedigering()) {
            "Kan ikke oppdatere grunnlag når behandlingen er låst"
        }
        feilHvis(behandling.steg != StegType.INNGANGSVILKÅR) {
            "Kan ikke oppdatere grunnlag når behandlingen er i annet steg enn vilkår."
        }
        feilHvis(behandling.type != BehandlingType.FØRSTEGANGSBEHANDLING && hentGrunnlagFom != null) {
            "Kan ikke sette henteFom når behandlingtype = ${behandling.type}"
        }

        val eksisterendeGrunnlag = vilkårperioderGrunnlagRepository.findByIdOrThrow(behandlingId)

        val forrigeHentetFom = eksisterendeGrunnlag.grunnlag.hentetInformasjon.fom
        val nyHentetFom = hentGrunnlagFom ?: forrigeHentetFom
        val tom = YearMonth.now().plusYears(1).atEndOfMonth()

        val nyGrunnlagsdata = hentGrunnlagsdata(behandlingId, nyHentetFom, tom)
        vilkårperioderGrunnlagRepository.update(eksisterendeGrunnlag.copy(grunnlag = nyGrunnlagsdata))
        val tidSidenForrigeHenting =
            ChronoUnit.HOURS.between(nyGrunnlagsdata.hentetInformasjon.tidspunktHentet, LocalDateTime.now())
        logger.info(
            "Oppdatert grunnlagsdata for behandling=$behandlingId timerSidenForrige=$tidSidenForrigeHenting forrigeHentetFom=$forrigeHentetFom hentGrunnlagFom=$hentGrunnlagFom",
        )
    }

    fun hentEllerOpprettGrunnlag(
        behandlingId: BehandlingId,
        vilkårperioder: Vilkårperioder,
    ): VilkårperioderGrunnlag? {
        val grunnlag = vilkårperioderGrunnlagRepository.findByBehandlingId(behandlingId)?.grunnlag

        if (grunnlag != null) {
            return grunnlag
        }

        val behandling = behandlingService.hentSaksbehandling(behandlingId)
        return if (behandling.status.behandlingErLåstForVidereRedigering()) {
            null
        } else {
            try {
                opprettGrunnlagsdata(behandling, vilkårperioder).grunnlag
            } catch (_: DuplicateKeyException) {
                logger.info("Grunnlag finnes allerede behandling=$behandlingId (mulig race condition). Henter eksisterende.")
                vilkårperioderGrunnlagRepository.findByBehandlingId(behandlingId)?.grunnlag
            }
        }
    }

    private fun opprettGrunnlagsdata(
        behandling: Saksbehandling,
        vilkårperioder: Vilkårperioder,
    ): VilkårperioderGrunnlagDomain {
        brukerfeilHvisIkke(tilgangService.harTilgangTilRolle(BehandlerRolle.SAKSBEHANDLER)) {
            "Behandlingen er ikke påbegynt. Kan ikke opprette vilkårperiode hvis man ikke er saksbehandler"
        }

        val fom = antallMånederBakITiden(behandling, vilkårperioder)
        val tom = YearMonth.now().plusYears(1).atEndOfMonth()

        val grunnlag = hentGrunnlagsdata(behandling.id, fom, tom)
        return vilkårperioderGrunnlagRepository.insert(
            VilkårperioderGrunnlagDomain(
                behandlingId = behandling.id,
                grunnlag = grunnlag,
            ),
        )
    }

    /**
     * Ved en førstegangsbehandling skal man bruke mottatt tidspunkt minus antall måneder for gitt stønadstype
     * Når man revurderer skal man hente grunnlag fra og med startdatoen til den første eksisterende vilkårperioden (målgruppe eller aktivitet), uavhengig når man søker fra
     */
    private fun antallMånederBakITiden(
        behandling: Saksbehandling,
        vilkårperioder: Vilkårperioder,
    ): LocalDate {
        val startdatoVilkårperiode = startdatoPåFørsteEksisterendeVilkårperiode(vilkårperioder)

        return startdatoVilkårperiode
            ?.let { minOf(it, grunnlagsdatoBehandling(behandling)) }
            ?: grunnlagsdatoBehandling(behandling)
    }

    /**
     * Henter grunnlagsdatoen for en behandling,
     * som er basert på mottatt eller opprettet tidspunkt minus antall måneder for stønadstypen.
     */
    private fun grunnlagsdatoBehandling(behandling: Saksbehandling): LocalDate {
        val mottattTidspunkt =
            søknadService.hentSøknadMetadata(behandling.id)?.mottattTidspunkt
                ?: behandling.opprettetTid

        return mottattTidspunkt
            .toLocalDate()
            .minusMonths(behandling.stønadstype.grunnlagAntallMånederBakITiden.toLong())
            .tilFørsteDagIMåneden()
    }

    private fun startdatoPåFørsteEksisterendeVilkårperiode(vilkårperioder: Vilkårperioder) =
        (vilkårperioder.aktiviteter.map { it.fom } + vilkårperioder.målgrupper.map { it.fom }).minOrNull()

    private fun hentGrunnlagsdata(
        behandlingId: BehandlingId,
        fom: LocalDate,
        tom: LocalDate,
    ): VilkårperioderGrunnlag {
        fagsakService.fagsakMedOppdatertPersonIdent(behandlingId)
        return VilkårperioderGrunnlag(
            aktivitet = hentGrunnlagAktvititet(behandlingId, fom, tom),
            ytelse = hentGrunnlagYtelse(behandlingId, fom, tom),
            hentetInformasjon =
                HentetInformasjon(
                    fom = fom,
                    tom = tom,
                    tidspunktHentet = LocalDateTime.now(),
                ),
        )
    }

    private fun hentGrunnlagAktvititet(
        behandlingId: BehandlingId,
        fom: LocalDate,
        tom: LocalDate,
    ) = GrunnlagAktivitet(
        aktiviteter =
            registerAktivitetService
                .hentAktiviteterForGrunnlagsdata(
                    ident = behandlingService.hentSaksbehandling(behandlingId).ident,
                    fom = fom,
                    tom = tom,
                ).map { RegisterAktivitet(it) },
    )

    private fun hentGrunnlagYtelse(
        behandlingId: BehandlingId,
        fom: LocalDate,
        tom: LocalDate,
    ): GrunnlagYtelse {
        val ytelserFraRegister = ytelseService.hentYtelseForGrunnlag(behandlingId = behandlingId, fom = fom, tom = tom)

        return GrunnlagYtelse(
            perioder =
                ytelserFraRegister.perioder
                    .map {
                        when (it) {
                            is YtelsePeriode.AAP ->
                                PeriodeGrunnlagYtelse.AAP(
                                    fom = it.fom,
                                    tom = it.tom,
                                    subtype = it.tilYtelseSubtype(),
                                )

                            is YtelsePeriode.Dagpenger ->
                                PeriodeGrunnlagYtelse.Dagpenger(
                                    fom = it.fom,
                                    tom = it.tom,
                                    gjenståendeDagerFraTelleverk = it.gjenståendeDagerFraTelleverk,
                                )

                            is YtelsePeriode.EnsligForsørger ->
                                PeriodeGrunnlagYtelse.EnsligForsørger(
                                    fom = it.fom,
                                    tom = it.tom,
                                    subtype = it.tilYtelseSubtype(),
                                    erNyttRegelverk2026 = it.erNyttRegelverk2026,
                                )

                            is YtelsePeriode.Omstillingsstønad ->
                                PeriodeGrunnlagYtelse.Omstillingsstønad(
                                    fom = it.fom,
                                    tom = it.tom,
                                )

                            is YtelsePeriode.TiltakspengerTPSak ->
                                PeriodeGrunnlagYtelse.TiltakspengerTPSak(
                                    fom = it.fom,
                                    tom = it.tom,
                                )

                            is YtelsePeriode.TiltakspengerArena ->
                                PeriodeGrunnlagYtelse.TiltakspengerArena(
                                    fom = it.fom,
                                    tom = it.tom,
                                )

                            is YtelsePeriode.Aktivitetspenger ->
                                PeriodeGrunnlagYtelse.Aktivitetspenger(
                                    fom = it.fom,
                                    tom = it.tom,
                                )

                            is YtelsePeriode.Arbeidssøker ->
                                PeriodeGrunnlagYtelse.Arbeidssøker(
                                    fom = it.fom,
                                    tom = it.tom,
                                )
                        }
                    }.slåSammenOverlappendeEllerPåfølgende(),
            kildeResultat =
                ytelserFraRegister.kildeResultat.map {
                    GrunnlagYtelse.KildeResultatYtelse(
                        type = it.type,
                        resultat = it.resultat,
                    )
                },
        )
    }
}
