package com.clara_santa_okinawa_associacao.associacao_okinawa_api.services;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.EspacoEvento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Evento;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@DisplayName("Sincronização Google Calendar")
class GoogleCalendarServiceTest {
    private static final String URL_TOKEN = "https://oauth2.googleapis.com/token";
    private static final String URL_EVENTOS =
            "https://www.googleapis.com/calendar/v3/calendars/primary/events";

    private record Fixture(
            GoogleCalendarService service,
            MockRestServiceServer servidor
    ) {}

    private Fixture criarFixture() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
        GoogleCalendarService service = new GoogleCalendarService(
                true,
                "primary",
                "client-id-local",
                "client-secret-local",
                "refresh-token-local",
                builder
        );
        return new Fixture(service, servidor);
    }

    private Evento evento() {
        Evento evento = new Evento();
        evento.setId(42);
        evento.setCodigoEspaco(EspacoEvento.SALAO);
        evento.setDtInicio(LocalDate.of(2026, 12, 15));
        evento.setDtFim(LocalDate.of(2026, 12, 15));
        evento.setDiaInteiro(false);
        evento.setHoraInicio(LocalTime.of(14, 0));
        evento.setHoraFim(LocalTime.of(16, 0));
        evento.setOperacaoSincronizacao("CRIAR");
        return evento;
    }

    private void esperarToken(MockRestServiceServer servidor) {
        servidor.expect(requestTo(URL_TOKEN))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("client_id=client-id-local"),
                        org.hamcrest.Matchers.containsString("client_secret=client-secret-local"),
                        org.hamcrest.Matchers.containsString("refresh_token=refresh-token-local"),
                        org.hamcrest.Matchers.containsString("grant_type=refresh_token")
                )))
                .andRespond(withSuccess(
                        "{\"access_token\":\"access-token-simulado\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON
                ));
    }

    @Test
    @DisplayName("Deve criar evento confirmado usando credenciais OAuth locais")
    void deveCriarEventoComOAuth() {
        // Arrange
        Fixture fixture = criarFixture();
        Evento evento = evento();
        esperarToken(fixture.servidor());
        fixture.servidor().expect(requestTo(URL_EVENTOS))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer access-token-simulado"))
                .andExpect(content().json("""
                        {
                          "id":"a0sc0000002a",
                          "summary":"Reserva - Salão",
                          "visibility":"private",
                          "start":{"dateTime":"2026-12-15T14:00:00-03:00","timeZone":"America/Sao_Paulo"},
                          "end":{"dateTime":"2026-12-15T16:00:00-03:00","timeZone":"America/Sao_Paulo"}
                        }
                        """))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        // Act
        fixture.service().sincronizar(evento);

        // Assert
        Assertions.assertEquals("primary", evento.getGoogleCalendarId());
        Assertions.assertEquals("a0sc0000002a", evento.getGoogleEventId());
        Assertions.assertNull(evento.getOperacaoSincronizacao());
        fixture.servidor().verify();
    }

    @Test
    @DisplayName("Deve atualizar o evento já vinculado ao calendário original")
    void deveAtualizarEventoExistente() {
        // Arrange
        Fixture fixture = criarFixture();
        Evento evento = evento();
        evento.setGoogleCalendarId("calendario-anterior");
        evento.setGoogleEventId("a0sc0000002a");
        evento.setOperacaoSincronizacao("ATUALIZAR");
        esperarToken(fixture.servidor());
        fixture.servidor().expect(requestTo(
                        "https://www.googleapis.com/calendar/v3/calendars/calendario-anterior/events/a0sc0000002a"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header("Authorization", "Bearer access-token-simulado"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        // Act
        fixture.service().sincronizar(evento);

        // Assert
        Assertions.assertEquals("calendario-anterior", evento.getGoogleCalendarId());
        Assertions.assertEquals("a0sc0000002a", evento.getGoogleEventId());
        Assertions.assertNull(evento.getOperacaoSincronizacao());
        fixture.servidor().verify();
    }

    @Test
    @DisplayName("Deve repetir criação idempotente após conflito de ID no Google")
    void deveRepetirCriacaoSemDuplicarEvento() {
        // Arrange
        Fixture fixture = criarFixture();
        Evento evento = evento();
        esperarToken(fixture.servidor());
        fixture.servidor().expect(requestTo(URL_EVENTOS))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        fixture.servidor().expect(requestTo(URL_EVENTOS + "/a0sc0000002a"))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        // Act
        fixture.service().sincronizar(evento);

        // Assert
        Assertions.assertEquals("a0sc0000002a", evento.getGoogleEventId());
        Assertions.assertNull(evento.getOperacaoSincronizacao());
        fixture.servidor().verify();
    }

    @Test
    @DisplayName("Deve excluir cancelamento e aceitar evento já removido")
    void deveExcluirEventoCanceladoDeFormaIdempotente() {
        // Arrange
        Fixture fixture = criarFixture();
        Evento evento = evento();
        evento.setGoogleCalendarId("primary");
        evento.setGoogleEventId("a0sc0000002a");
        evento.setOperacaoSincronizacao("EXCLUIR");
        esperarToken(fixture.servidor());
        fixture.servidor().expect(requestTo(URL_EVENTOS + "/a0sc0000002a"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("Authorization", "Bearer access-token-simulado"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        // Act
        fixture.service().sincronizar(evento);

        // Assert
        Assertions.assertNull(evento.getOperacaoSincronizacao());
        fixture.servidor().verify();
    }

    @Test
    @DisplayName("Deve converter término inclusivo de dia inteiro em término exclusivo")
    void deveEnviarFimExclusivoParaDiaInteiro() {
        // Arrange
        Fixture fixture = criarFixture();
        Evento evento = evento();
        evento.setDiaInteiro(true);
        evento.setHoraInicio(null);
        evento.setHoraFim(null);
        evento.setDtFim(LocalDate.of(2026, 12, 17));
        esperarToken(fixture.servidor());
        fixture.servidor().expect(requestTo(URL_EVENTOS))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "start":{"date":"2026-12-15"},
                          "end":{"date":"2026-12-18"}
                        }
                        """, false))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        // Act
        fixture.service().sincronizar(evento);

        // Assert
        fixture.servidor().verify();
    }
}
