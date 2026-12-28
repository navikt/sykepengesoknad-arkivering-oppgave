package no.nav.helse.flex.tittel

import no.nav.helse.flex.domain.Soknad
import no.nav.helse.flex.domain.dto.Arbeidssituasjon
import no.nav.helse.flex.domain.dto.FiskerLottOgHyre
import no.nav.helse.flex.domain.dto.Soknadstype
import no.nav.helse.flex.domain.dto.harInntektsopplysninger
import no.nav.helse.flex.util.DatoUtil

fun Soknad.periodeTekst(): String = "for perioden ${fom!!.format(DatoUtil.norskDato)} til ${tom!!.format(DatoUtil.norskDato)}"

private fun Soknad.skapTittelForNaringsdrivendeFrilanser(): String {
    val vedlegg =
        if (sporsmal.harInntektsopplysninger()) {
            " - med forespørsel om inntektsdokumentasjon"
        } else {
            ""
        }

    return "Søknad om sykepenger for ${presentabelArbeidssituasjon()} ${periodeTekst()}$vedlegg"
}

private fun Soknad.presentabelArbeidssituasjon(): String? =
    when (this.arbeidssituasjon) {
        Arbeidssituasjon.NAERINGSDRIVENDE -> {
            "næringsdrivende"
        }

        Arbeidssituasjon.FISKER -> {
            var fiskeTekst = "fisker"
            if (fiskerBlad != null) {
                fiskeTekst += " på blad $fiskerBlad"
            }
            if (fiskerLottOgHyre != null) {
                fiskeTekst += " med ${lottOgHyreTekst(fiskerLottOgHyre)}"
            }
            fiskeTekst
        }

        Arbeidssituasjon.ANNET -> {
            "uavklart arbeidssituasjon"
        }

        null -> {
            throw RuntimeException(
                "Arbeidssituasjon er null, dette skal ikke kunne skje på nye data. " +
                    "Det er 2 gamle næringsdrivende søknader som mangler arbeidssituasjon",
            )
        }

        else -> {
            this.arbeidssituasjon.toString().lowercase()
        }
    }

fun lottOgHyreTekst(fiskerLottOgHyre: FiskerLottOgHyre): String =
    when (fiskerLottOgHyre) {
        FiskerLottOgHyre.LOTT -> "lott"
        FiskerLottOgHyre.HYRE -> "hyre"
        FiskerLottOgHyre.BEGGE -> "lott og hyre"
    }

fun Soknad.skapTittel(): String =
    when (soknadstype) {
        Soknadstype.OPPHOLD_UTLAND -> "Søknad om å beholde sykepenger utenfor EØS"
        Soknadstype.SELVSTENDIGE_OG_FRILANSERE -> skapTittelForNaringsdrivendeFrilanser()
        Soknadstype.ARBEIDSTAKERE -> "Søknad om sykepenger ${periodeTekst()}"
        Soknadstype.FRISKMELDT_TIL_ARBEIDSFORMIDLING -> "Søknad om sykepenger ved friskmelding til arbeidsformidling ${periodeTekst()}"
        Soknadstype.ARBEIDSLEDIG -> "Søknad om sykepenger for arbeidsledig ${periodeTekst()}"
        Soknadstype.BEHANDLINGSDAGER -> "Søknad om enkeltstående behandlingsdager for ${presentabelArbeidssituasjon()} ${periodeTekst()}"
        Soknadstype.ANNET_ARBEIDSFORHOLD -> "Søknad om sykepenger for ${presentabelArbeidssituasjon()} ${periodeTekst()}"
        Soknadstype.REISETILSKUDD -> "Søknad om reisetilskudd ${periodeTekst()}"
        Soknadstype.GRADERT_REISETILSKUDD -> "Søknad om sykepenger med reisetilskudd ${periodeTekst()}"
        Soknadstype.FISKERE -> "Søknad om sykepenger for ${presentabelArbeidssituasjon()} ${periodeTekst()}"
    }
