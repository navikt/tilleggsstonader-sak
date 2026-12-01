package no.nav.tilleggsstonader.sak.brev.kjørelistebrev

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingMetode
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.behandlingsflyt.StegType
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Fil
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.BehandlerRolle
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.SikkerhetContext
import no.nav.tilleggsstonader.sak.interntVedtak.HtmlifyClient
import no.nav.tilleggsstonader.sak.journalføring.FamilieDokumentClient
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.tilgang.TilgangService
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.PrivatBilOppsummertBeregningDto
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.finnSatserBruktIBeregning
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.oppsummerBeregningPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørDagligReise
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class KjørelisteBehandlingBrevService(
    private val kjørelisteBehandlingBrevRepository: KjørelisteBehandlingBrevRepository,
    private val familieDokumentClient: FamilieDokumentClient,
    private val htmlifyClient: HtmlifyClient,
    private val personService: PersonService,
    private val vedtakService: VedtakService,
    private val behandlingService: BehandlingService,
    private val tilgangService: TilgangService,
    private val oppgaveService: OppgaveService,
) {
    fun hentEllerGenererBrev(behandlingId: BehandlingId): KjørelisteBehandlingBrev {
        val saksbehandling = behandlingService.hentSaksbehandling(behandlingId)
        val eksisterendeBrev = kjørelisteBehandlingBrevRepository.findByBehandlingId(behandlingId)

        if (saksbehandling.status.behandlingErLåstForVidereRedigering()) {
            brukerfeilHvis(eksisterendeBrev == null) {
                "Finner ikke kjørelistebrev for behandlingId=$behandlingId. Det er nok fordi et brev ikke har blitt laget enda."
            }
            if (saksbehandling.status == BehandlingStatus.FATTER_VEDTAK &&
                skalSetteInnloggetSomBeslutter(saksbehandling, eksisterendeBrev)
            ) {
                return lagreBrevMedInnloggetBeslutter(saksbehandling, eksisterendeBrev)
            }

            return eksisterendeBrev
        }

        return lagreBrevMedInnloggetSaksbehandler(saksbehandling, eksisterendeBrev?.begrunnelse, eksisterendeBrev)
    }

    fun oppdaterBegrunnelseOgGenererBrev(
        behandlingId: BehandlingId,
        begrunnelseFraRequest: String,
    ): KjørelisteBehandlingBrev {
        val saksbehandling = behandlingService.hentSaksbehandling(behandlingId)
        saksbehandling.status.validerKanBehandlingRedigeres()
        val eksisterendeBrev = kjørelisteBehandlingBrevRepository.findByBehandlingId(behandlingId)
        val begrunnelse = normaliserBegrunnelseFraRequest(begrunnelseFraRequest)
        return lagreBrevMedInnloggetSaksbehandler(saksbehandling, begrunnelse, eksisterendeBrev)
    }

    fun lagSaksbehandlerbrev(saksbehandling: Saksbehandling): KjørelisteBehandlingBrev {
        saksbehandling.status.validerKanBehandlingRedigeres()
        val eksisterendeBrev = hentBrev(saksbehandling.id)
        return lagreBrevMedInnloggetSaksbehandler(saksbehandling, eksisterendeBrev.begrunnelse, eksisterendeBrev)
    }

    fun lagEndeligBeslutterbrev(saksbehandling: Saksbehandling) {
        feilHvis(saksbehandling.steg != StegType.BESLUTTE_VEDTAK || saksbehandling.status != BehandlingStatus.FATTER_VEDTAK) {
            "Behandling er i feil steg=${saksbehandling.steg} status=${saksbehandling.status}"
        }
        feilHvis(saksbehandling.behandlingMetode != BehandlingMetode.MANUELL) {
            "Kan ikke lage beslutterbrev for kjørelistebehandling=${saksbehandling.id} som ikke er manuell"
        }

        val brev = hentBrev(saksbehandling.id)

        // Deresom beslutter i brevet allerede er satt til den innloggede brukeren trenger vi ikke å lagre det på nytt
        if (brev.saksbehandlersignatur == null || brev.beslutterIdent == SikkerhetContext.hentSaksbehandler()) {
            return
        }

        lagreBrevMedInnloggetBeslutter(saksbehandling, brev)
    }

    private fun normaliserBegrunnelseFraRequest(begrunnelseFraRequest: String): String? =
        begrunnelseFraRequest.takeIf { it.isNotBlank() }?.trim()

    fun hentBrev(behandlingId: BehandlingId): KjørelisteBehandlingBrev {
        val brev = kjørelisteBehandlingBrevRepository.findByBehandlingId(behandlingId)

        brukerfeilHvis(brev == null) {
            "Finner ikke kjørelistebrev for behandlingId=$behandlingId. Det er nok fordi et brev ikke har blitt laget enda."
        }

        return brev
    }

    private fun skalSetteInnloggetSomBeslutter(
        saksbehandling: Saksbehandling,
        brev: KjørelisteBehandlingBrev,
    ): Boolean {
        if (saksbehandling.behandlingMetode != BehandlingMetode.MANUELL || brev.saksbehandlersignatur == null) {
            return false
        }

        val innloggetSaksbehandlerIdent = SikkerhetContext.hentSaksbehandler()
        val erBeslutter = tilgangService.harTilgangTilRolle(BehandlerRolle.BESLUTTER)

        return erBeslutter &&
            innloggetSaksbehandlerIdent != brev.saksbehandlerIdent &&
            innloggetSaksbehandlerIdent != brev.beslutterIdent &&
            eierGodkjenneVedtakOppgave(saksbehandling.id, innloggetSaksbehandlerIdent)
    }

    private fun eierGodkjenneVedtakOppgave(
        behandlingId: BehandlingId,
        innlogget: String,
    ): Boolean =
        oppgaveService
            .hentOppgaveDomainSomIkkeErFerdigstilt(behandlingId, Oppgavetype.GodkjenneVedtak)
            ?.tilordnetSaksbehandler == innlogget

    private fun lagreBrevMedInnloggetSaksbehandler(
        saksbehandling: Saksbehandling,
        begrunnelse: String?,
        eksisterendeBrev: KjørelisteBehandlingBrev?,
    ): KjørelisteBehandlingBrev =
        lagreBrev(
            saksbehandling = saksbehandling,
            begrunnelse = begrunnelse,
            eksisterendeBrev = eksisterendeBrev,
            signaturer =
                Signaturer(
                    saksbehandlerIdent = SikkerhetContext.hentSaksbehandlerEllerSystembruker(),
                    saksbehandlersignatur =
                        if (saksbehandling.behandlingMetode == BehandlingMetode.AUTOMATISK) {
                            null
                        } else {
                            SikkerhetContext.hentSaksbehandlerNavn(strict = true)
                        },
                ),
        )

    private fun lagreBrevMedInnloggetBeslutter(
        saksbehandling: Saksbehandling,
        brev: KjørelisteBehandlingBrev,
    ): KjørelisteBehandlingBrev =
        lagreBrev(
            saksbehandling = saksbehandling,
            begrunnelse = brev.begrunnelse,
            eksisterendeBrev = brev,
            signaturer =
                Signaturer(
                    saksbehandlerIdent = brev.saksbehandlerIdent,
                    saksbehandlersignatur = brev.saksbehandlersignatur,
                    beslutterIdent = SikkerhetContext.hentSaksbehandler(),
                    besluttersignatur = SikkerhetContext.hentSaksbehandlerNavn(strict = true),
                ),
        )

    private data class Signaturer(
        val saksbehandlerIdent: String,
        val saksbehandlersignatur: String?,
        val beslutterIdent: String? = null,
        val besluttersignatur: String? = null,
    )

    private fun genererHtml(
        saksbehandling: Saksbehandling,
        begrunnelse: String?,
        signaturer: Signaturer,
    ): String {
        val vedtaksdata = vedtakService.hentVedtak<InnvilgelseEllerOpphørDagligReise>(saksbehandling.id).data
        val beregningsresultatPrivatBil = vedtaksdata.beregningsresultat.privatBil
        val rammevedtak = vedtaksdata.rammevedtakPrivatBil

        brukerfeilHvis(beregningsresultatPrivatBil == null || rammevedtak == null) {
            "Finner ikke beregningsresultat for privat bil for behandling ${saksbehandling.id}"
        }

        val oppsummertBeregning =
            oppsummerBeregningPrivatBil(beregningsresultatPrivatBil, rammevedtak)
                .filtrerBortPerioderFraTidligereVedtak()
        val request =
            KjørelisteBehandlingBrevRequest(
                navn = personService.hentVisningsnavnForPerson(saksbehandling.ident),
                ident = saksbehandling.ident,
                behandletDato = LocalDate.now(),
                saksbehandlerSignatur = signaturer.saksbehandlersignatur,
                beslutterSignatur = signaturer.besluttersignatur,
                behandlendeEnhet = utledBehandlendeEnhet(saksbehandling.stønadstype),
                beregning = oppsummertBeregning,
                satser = oppsummertBeregning.finnSatserBruktIBeregning(),
                begrunnelse = begrunnelse,
            )

        return htmlifyClient.genererKjørelisteBehandlingBrev(request)
    }

    private fun utledBehandlendeEnhet(stønadstype: Stønadstype): String =
        when (stønadstype) {
            Stønadstype.DAGLIG_REISE_TSR -> "Nav Tiltak Oslo"
            Stønadstype.DAGLIG_REISE_TSO -> "Nav Arbeid og ytelser"
            else -> error("Uforventet stønadstype $stønadstype i en kjørelistebehandling")
        }

    private fun PrivatBilOppsummertBeregningDto.filtrerBortPerioderFraTidligereVedtak() =
        copy(
            reiser =
                reiser
                    .map { reise -> reise.copy(perioder = reise.perioder.filter { !it.fraTidligereVedtak }) }
                    .filter { it.perioder.isNotEmpty() },
        )

    private fun lagreBrev(
        saksbehandling: Saksbehandling,
        begrunnelse: String?,
        eksisterendeBrev: KjørelisteBehandlingBrev?,
        signaturer: Signaturer,
    ): KjørelisteBehandlingBrev {
        val html = genererHtml(saksbehandling, begrunnelse, signaturer)
        val pdf =
            if (eksisterendeBrev != null && eksisterendeBrev.saksbehandlerHtml == html) {
                eksisterendeBrev.pdf.bytes
            } else {
                familieDokumentClient.genererPdf(html)
            }

        val brev =
            KjørelisteBehandlingBrev(
                behandlingId = saksbehandling.id,
                saksbehandlerHtml = html,
                pdf = Fil(pdf),
                saksbehandlerIdent = signaturer.saksbehandlerIdent,
                saksbehandlersignatur = signaturer.saksbehandlersignatur,
                beslutterIdent = signaturer.beslutterIdent,
                besluttersignatur = signaturer.besluttersignatur,
                begrunnelse = begrunnelse,
            )

        if (eksisterendeBrev != null) {
            kjørelisteBehandlingBrevRepository.update(brev)
        } else {
            kjørelisteBehandlingBrevRepository.insert(brev)
        }

        return brev
    }
}
