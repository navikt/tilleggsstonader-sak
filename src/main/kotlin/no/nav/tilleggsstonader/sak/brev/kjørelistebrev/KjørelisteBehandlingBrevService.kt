package no.nav.tilleggsstonader.sak.brev.kjørelistebrev

import no.nav.tilleggsstonader.kontrakter.felles.Stønadstype
import no.nav.tilleggsstonader.kontrakter.oppgave.Oppgavetype
import no.nav.tilleggsstonader.libs.feil.brukerfeilHvis
import no.nav.tilleggsstonader.libs.feil.feil
import no.nav.tilleggsstonader.libs.feil.feilHvis
import no.nav.tilleggsstonader.sak.behandling.BehandlingService
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingMetode
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingResultat
import no.nav.tilleggsstonader.sak.behandling.domain.BehandlingStatus
import no.nav.tilleggsstonader.sak.behandling.domain.Saksbehandling
import no.nav.tilleggsstonader.sak.brev.brevmottaker.BrevmottakerVedtaksbrevRepository
import no.nav.tilleggsstonader.sak.brev.brevmottaker.domain.MottakerRolle
import no.nav.tilleggsstonader.sak.felles.domain.BehandlingId
import no.nav.tilleggsstonader.sak.infrastruktur.database.Fil
import no.nav.tilleggsstonader.sak.infrastruktur.sikkerhet.SikkerhetContext
import no.nav.tilleggsstonader.sak.interntVedtak.HtmlifyClient
import no.nav.tilleggsstonader.sak.journalføring.FamilieDokumentClient
import no.nav.tilleggsstonader.sak.journalføring.JournalpostService
import no.nav.tilleggsstonader.sak.opplysninger.oppgave.OppgaveService
import no.nav.tilleggsstonader.sak.opplysninger.pdl.PersonService
import no.nav.tilleggsstonader.sak.opplysninger.tilordnetSaksbehandler.TilordnetSaksbehandlerClient
import no.nav.tilleggsstonader.sak.vedtak.VedtakService
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.PrivatBilOppsummertBeregningDto
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.finnSatserBruktIBeregning
import no.nav.tilleggsstonader.sak.vedtak.dagligReise.oppsummerBeregningPrivatBil
import no.nav.tilleggsstonader.sak.vedtak.domain.InnvilgelseEllerOpphørDagligReise
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.TotrinnskontrollService
import no.nav.tilleggsstonader.sak.vedtak.totrinnskontroll.domain.TotrinnInternStatus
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
    private val totrinnskontrollService: TotrinnskontrollService,
    private val oppgaveService: OppgaveService,
    private val tilordnetSaksbehandlerClient: TilordnetSaksbehandlerClient,
    private val brevmottakerVedtaksbrevRepository: BrevmottakerVedtaksbrevRepository,
    private val journalpostService: JournalpostService,
) {
    fun opprettBrevHvisDetIkkeFinnes(behandlingId: BehandlingId) {
        if (kjørelisteBehandlingBrevRepository.findByBehandlingId(behandlingId) == null) {
            val saksbehandling = behandlingService.hentSaksbehandling(behandlingId)
            lagreBrev(generer(saksbehandling, begrunnelse = null), eksisterende = null)
        }
    }

    fun hentEllerGenererBrev(behandlingId: BehandlingId): KjørelisteBehandlingBrev {
        val saksbehandling = behandlingService.hentSaksbehandling(behandlingId)
        brukerfeilHvis(!saksbehandling.erKjørelisteBehandling()) {
            "BehandlingId=$behandlingId er ikke en kjørelistebehandling."
        }
        val eksisterende = kjørelisteBehandlingBrevRepository.findByBehandlingId(behandlingId)

        if (saksbehandling.status == BehandlingStatus.FERDIGSTILT && saksbehandling.resultat == BehandlingResultat.INNVILGET) {
            return KjørelisteBehandlingBrev(pdf = hentJournalførtPdf(behandlingId), begrunnelse = eksisterende?.begrunnelse)
        }

        val låst = saksbehandling.status.behandlingErLåstForVidereRedigering()
        brukerfeilHvis(eksisterende == null && låst) {
            "Finner ikke kjørelistebrev for behandlingId=$behandlingId. Det er nok fordi et brev ikke har blitt laget enda."
        }
        val brev = generer(saksbehandling, eksisterende?.begrunnelse)
        return (if (låst) brev else lagreBrev(brev, eksisterende)).tilBrev()
    }

    fun genererBrevForJournalføring(saksbehandling: Saksbehandling): KjørelisteBehandlingBrev {
        val eksisterende = kjørelisteBehandlingBrevRepository.findByBehandlingId(saksbehandling.id)
        val brev = generer(saksbehandling, eksisterende?.begrunnelse)
        return lagreBrev(brev, eksisterende).tilBrev()
    }

    private fun hentJournalførtPdf(behandlingId: BehandlingId): ByteArray {
        val journalpostId =
            brevmottakerVedtaksbrevRepository
                .findByBehandlingId(behandlingId)
                .singleOrNull { it.mottaker.mottakerRolle == MottakerRolle.BRUKER }
                ?.journalpostId
        brukerfeilHvis(journalpostId == null) {
            "Finner ikke journalført kjørelistebrev for behandlingId=$behandlingId."
        }
        val journalpost = journalpostService.hentJournalpost(journalpostId)
        val dokumentInfoId =
            journalpost.dokumenter?.firstOrNull()?.dokumentInfoId
                ?: feil("Finner ikke hoveddokument for journalpost=$journalpostId")
        return journalpostService.hentDokument(journalpost, dokumentInfoId)
    }

    fun oppdaterBegrunnelseOgGenererBrev(
        behandlingId: BehandlingId,
        begrunnelseFraRequest: String,
    ): KjørelisteBehandlingBrev {
        val saksbehandling = behandlingService.hentSaksbehandling(behandlingId)
        saksbehandling.status.validerKanBehandlingRedigeres()

        val begrunnelse = begrunnelseFraRequest.trim().takeIf { it.isNotEmpty() }
        val eksisterende = kjørelisteBehandlingBrevRepository.findByBehandlingId(behandlingId)
        return lagreBrev(generer(saksbehandling, begrunnelse), eksisterende).tilBrev()
    }

    private fun generer(
        saksbehandling: Saksbehandling,
        begrunnelse: String?,
    ): LagretKjørelisteBehandlingBrev {
        val signaturer = utledSignaturer(saksbehandling)
        val html = genererHtml(saksbehandling, begrunnelse, signaturer)
        return LagretKjørelisteBehandlingBrev(
            behandlingId = saksbehandling.id,
            saksbehandlerHtml = html,
            pdf = Fil(familieDokumentClient.genererPdf(html)),
            saksbehandlerIdent = signaturer.saksbehandlerIdent,
            begrunnelse = begrunnelse,
        )
    }

    private fun lagreBrev(
        brev: LagretKjørelisteBehandlingBrev,
        eksisterende: LagretKjørelisteBehandlingBrev?,
    ): LagretKjørelisteBehandlingBrev =
        if (eksisterende == null) {
            kjørelisteBehandlingBrevRepository.insert(brev)
        } else {
            kjørelisteBehandlingBrevRepository.update(brev.copy(opprettetTid = eksisterende.opprettetTid))
        }

    private fun LagretKjørelisteBehandlingBrev.tilBrev() = KjørelisteBehandlingBrev(pdf = pdf.bytes, begrunnelse = begrunnelse)

    private data class Signaturer(
        val saksbehandlerIdent: String = SikkerhetContext.SYSTEM_FORKORTELSE,
        val saksbehandlersignatur: String? = null,
        val besluttersignatur: String? = null,
    ) {
        companion object {
            fun ingenSignatur() = Signaturer()
        }
    }

    /**
     * - Automatisk behandling: ingen signaturer.
     * - Under saksbehandling: innlogget saksbehandler.
     * - Hos beslutter: saksbehandler som sendte til beslutter, og beslutter som eier godkjenningsoppgaven.
     *   Hvem som leser brevet påvirker ikke signaturene.
     * - Etter godkjenning: saksbehandler og beslutter fra den godkjente totrinnskontrollen.
     */
    private fun utledSignaturer(saksbehandling: Saksbehandling): Signaturer {
        if (saksbehandling.behandlingMetode == BehandlingMetode.AUTOMATISK) {
            return Signaturer.ingenSignatur()
        }

        if (!saksbehandling.status.behandlingErLåstForVidereRedigering()) {
            return Signaturer(
                saksbehandlerIdent = SikkerhetContext.hentSaksbehandlerEllerSystembruker(),
                saksbehandlersignatur = SikkerhetContext.hentSaksbehandlerNavn(strict = true),
            )
        }

        val totrinnskontroll = totrinnskontrollService.hentTotrinnskontroll(saksbehandling.id)
        val saksbehandlerIdent = totrinnskontroll?.saksbehandler?.takeIf { kanSignere(it) }

        return when {
            saksbehandling.status == BehandlingStatus.FATTER_VEDTAK &&
                totrinnskontroll?.status == TotrinnInternStatus.KAN_FATTE_VEDTAK -> {
                feilHvis(saksbehandlerIdent == null) {
                    "Fant ikke saksbehandler for kjørelistebrev i behandling=${saksbehandling.id}"
                }
                val beslutterIdent =
                    oppgaveService
                        .hentOppgaveDomainSomIkkeErFerdigstilt(saksbehandling.id, Oppgavetype.GodkjenneVedtak)
                        ?.tilordnetSaksbehandler
                        ?.takeIf { kanSignere(it) && it != saksbehandlerIdent && it == SikkerhetContext.hentSaksbehandler() }
                Signaturer(
                    saksbehandlerIdent = saksbehandlerIdent,
                    saksbehandlersignatur = hentNavn(saksbehandlerIdent),
                    besluttersignatur = beslutterIdent?.let { hentNavn(it) },
                )
            }

            totrinnskontroll?.status == TotrinnInternStatus.GODKJENT -> {
                val beslutterIdent = totrinnskontroll.beslutter?.takeIf { kanSignere(it) }
                feilHvis(saksbehandlerIdent == null || beslutterIdent == null) {
                    "Mangler saksbehandler eller beslutter for godkjent kjørelistebehandling=${saksbehandling.id}"
                }
                Signaturer(
                    saksbehandlerIdent = saksbehandlerIdent,
                    saksbehandlersignatur = hentNavn(saksbehandlerIdent),
                    besluttersignatur = hentNavn(beslutterIdent),
                )
            }

            else ->
                feil(
                    "Kan ikke utlede signaturer for kjørelistebrev i behandling=${saksbehandling.id} " +
                        "med status=${saksbehandling.status} og totrinnskontroll=${totrinnskontroll?.status}",
                )
        }
    }

    // Systembrukeren (VL) skal aldri signere brev
    private fun kanSignere(ident: String) = ident.isNotBlank() && ident != SikkerhetContext.SYSTEM_FORKORTELSE

    private fun hentNavn(navIdent: String): String =
        tilordnetSaksbehandlerClient.hentSaksbehandlerInfo(navIdent).let { "${it.fornavn} ${it.etternavn}" }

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
                behandletDato = saksbehandling.vedtakstidspunkt?.toLocalDate() ?: LocalDate.now(),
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
}
