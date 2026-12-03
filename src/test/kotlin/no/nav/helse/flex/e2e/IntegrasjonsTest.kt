package no.nav.helse.flex.e2e

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lagSoknad
import no.nav.helse.flex.*
import no.nav.helse.flex.domain.DokumentTypeDTO
import no.nav.helse.flex.domain.OppdateringstypeDTO
import no.nav.helse.flex.domain.OppgaveDTO
import no.nav.helse.flex.mockdispatcher.SykepengesoknadMockDispatcher
import no.nav.helse.flex.service.*
import no.nav.helse.flex.sykepengesoknad.kafka.ArbeidssituasjonDTO
import no.nav.helse.flex.sykepengesoknad.kafka.FiskerBladDTO
import no.nav.helse.flex.sykepengesoknad.kafka.SoknadstypeDTO
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.test.annotation.DirtiesContext
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.readValue
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.TimeUnit

@DirtiesContext
class IntegrasjonsTest : FellesTestOppsett() {
    @Test
    fun `En arbeidsledigsøknad får behandlingstema ab0426 og takler at bømlo sier opprett`() {
        val soknadId = UUID.randomUUID()
        val søknad =
            lagSoknad(soknadId).copy(
                type = SoknadstypeDTO.ARBEIDSLEDIG,
                arbeidssituasjon = ArbeidssituasjonDTO.ARBEIDSLEDIG,
            )

        SykepengesoknadMockDispatcher.enque(søknad)

        leggSoknadPaaKafka(søknad)
        oppgaveOpprettelse.behandleOppgaver(Instant.now().plus(249, ChronoUnit.HOURS))

        val oppgaveRequest = oppgaveMockWebserver.takeRequest(2, TimeUnit.SECONDS)!!
        assertThat(oppgaveRequest.requestLine).isEqualTo("POST /api/v1/oppgaver HTTP/1.1")
        val oppgaveRequestBody = objectMapper.readValue<OppgaveRequest>(oppgaveRequest.bodyAsString())
        assertThat(oppgaveRequestBody.behandlingstema).isEqualTo("ab0426")

        leggOppgavePåAivenKafka(OppgaveDTO(DokumentTypeDTO.Søknad, OppdateringstypeDTO.Opprett, soknadId))
        oppgaveOpprettelse.behandleOppgaver()
        oppgaveMockWebserver.takeRequest(1, TimeUnit.SECONDS).shouldBeNull()

        val pdfRequest = pdfMockWebserver.takeRequest(10, TimeUnit.SECONDS)!!
        val pdfRequestBody = objectMapper.readValue<JsonNode>(pdfRequest.bodyAsString())
        pdfRequestBody.get("arbeidssituasjonTekst").stringValue() shouldBe "arbeidsledig"
    }

    @Test
    fun `En vernepliktigsøknad får riktig oppgavebeskrivelse og arbeidssituasjon i PDF`() {
        val soknadId = UUID.randomUUID()
        val soknad =
            lagSoknad(soknadId).copy(
                type = SoknadstypeDTO.ANNET_ARBEIDSFORHOLD,
                arbeidssituasjon = ArbeidssituasjonDTO.VERNEPLIKTIG,
            )

        SykepengesoknadMockDispatcher.enque(soknad)

        leggSoknadPaaKafka(soknad)
        oppgaveOpprettelse.behandleOppgaver(Instant.now().plus(249, ChronoUnit.HOURS))

        val oppgaveRequest = oppgaveMockWebserver.takeRequest(2, TimeUnit.SECONDS)!!
        assertThat(oppgaveRequest.requestLine).isEqualTo("POST /api/v1/oppgaver HTTP/1.1")
        val oppgaveRequestBody = objectMapper.readValue<OppgaveRequest>(oppgaveRequest.bodyAsString())
        assertThat(oppgaveRequestBody.behandlingstema).isEqualTo("ab0061")
        assertThat(oppgaveRequestBody.beskrivelse).isEqualTo(
            """
            Søknad om sykepenger for vernepliktig for perioden 04.05.2019 til 08.05.2019

            Har systemet gode integrasjonstester?
            Ja
            """.trimIndent(),
        )

        val pdfRequest = pdfMockWebserver.takeRequest(10, TimeUnit.SECONDS)!!
        val pdfRequestBody = objectMapper.readValue<JsonNode>(pdfRequest.bodyAsString())
        pdfRequestBody.get("arbeidssituasjonTekst").stringValue() shouldBe "vernepliktig"
    }

    @Test
    fun `En søknad med arbeidssituasjon ANNET får riktig oppgavebeskrivelse og arbeidssituasjon i PDF`() {
        val soknadId = UUID.randomUUID()
        val soknad =
            lagSoknad(soknadId).copy(
                type = SoknadstypeDTO.ANNET_ARBEIDSFORHOLD,
                arbeidssituasjon = ArbeidssituasjonDTO.ANNET,
            )

        SykepengesoknadMockDispatcher.enque(soknad)

        leggSoknadPaaKafka(soknad)
        oppgaveOpprettelse.behandleOppgaver(Instant.now().plus(249, ChronoUnit.HOURS))

        val oppgaveRequest = oppgaveMockWebserver.takeRequest(2, TimeUnit.SECONDS)!!
        assertThat(oppgaveRequest.requestLine).isEqualTo("POST /api/v1/oppgaver HTTP/1.1")
        val oppgaveRequestBody = objectMapper.readValue<OppgaveRequest>(oppgaveRequest.bodyAsString())
        assertThat(oppgaveRequestBody.behandlingstema).isEqualTo("ab0061")
        assertThat(oppgaveRequestBody.beskrivelse).isEqualTo(
            """
            Søknad om sykepenger for uavklart arbeidssituasjon for perioden 04.05.2019 til 08.05.2019

            Har systemet gode integrasjonstester?
            Ja
            """.trimIndent(),
        )

        val pdfRequest = pdfMockWebserver.takeRequest(10, TimeUnit.SECONDS)!!
        val pdfRequestBody = objectMapper.readValue<JsonNode>(pdfRequest.bodyAsString())
        pdfRequestBody.get("arbeidssituasjonTekst").stringValue() shouldBe "annet"
    }

    @Test
    fun `En fiskersøknad med fiskerblad i oppgavebeskrivelsen`() {
        val soknadId = UUID.randomUUID()
        val soknad =
            lagSoknad(soknadId).copy(
                type = SoknadstypeDTO.SELVSTENDIGE_OG_FRILANSERE,
                arbeidssituasjon = ArbeidssituasjonDTO.FISKER,
                fiskerBlad = FiskerBladDTO.A,
            )

        SykepengesoknadMockDispatcher.enque(soknad)

        leggSoknadPaaKafka(soknad)
        oppgaveOpprettelse.behandleOppgaver(Instant.now().plus(249, ChronoUnit.HOURS))

        val oppgaveRequest = oppgaveMockWebserver.takeRequest(2, TimeUnit.SECONDS)!!
        assertThat(oppgaveRequest.requestLine).isEqualTo("POST /api/v1/oppgaver HTTP/1.1")
        val oppgaveRequestBody = objectMapper.readValue<OppgaveRequest>(oppgaveRequest.bodyAsString())
        assertThat(oppgaveRequestBody.behandlingstema).isEqualTo("ab0061")
        assertThat(oppgaveRequestBody.beskrivelse).isEqualTo(
            """
            Søknad om sykepenger for fisker på blad A for perioden 04.05.2019 til 08.05.2019
            
            Har systemet gode integrasjonstester?
            Ja
            """.trimIndent(),
        )

        val pdfRequest = pdfMockWebserver.takeRequest(10, TimeUnit.SECONDS)!!
        val pdfRequestBody = objectMapper.readValue<JsonNode>(pdfRequest.bodyAsString())
        pdfRequestBody.get("arbeidssituasjonTekst").stringValue() shouldBe "fisker"
    }

    @Test
    fun `En friskmeldt til arbeidsformidlingsøknad`() {
        val soknadId = UUID.randomUUID()
        val søknad =
            lagSoknad(soknadId).copy(
                type = SoknadstypeDTO.FRISKMELDT_TIL_ARBEIDSFORMIDLING,
            )

        SykepengesoknadMockDispatcher.enque(søknad)

        leggSoknadPaaKafka(søknad)
        oppgaveOpprettelse.behandleOppgaver(Instant.now().plus(249, ChronoUnit.HOURS))

        val oppgaveRequest = oppgaveMockWebserver.takeRequest(2, TimeUnit.SECONDS)!!
        assertThat(oppgaveRequest.requestLine).isEqualTo("POST /api/v1/oppgaver HTTP/1.1")
        val oppgaveRequestBody = objectMapper.readValue<OppgaveRequest>(oppgaveRequest.bodyAsString())
        assertThat(oppgaveRequestBody.behandlingstema).isEqualTo("ab0352")
        assertThat(oppgaveRequestBody.beskrivelse).isEqualTo(
            """
            Søknad om sykepenger ved friskmelding til arbeidsformidling for perioden 04.05.2019 til 08.05.2019

            Har systemet gode integrasjonstester?
            Ja
            """.trimIndent(),
        )

        pdfMockWebserver.takeRequest(10, TimeUnit.SECONDS)!!
    }
}
