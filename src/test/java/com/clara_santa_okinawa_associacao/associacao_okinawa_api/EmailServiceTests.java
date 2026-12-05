package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.EmailService;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailServiceTests {

    @Test
    void enviaMensagemComRemetenteDestinoAssuntoEConteudoConfigurados() {
        JavaMailSender sender = mock(JavaMailSender.class);
        EmailService service = new EmailService(sender, "noreply@example.com");

        service.enviarEmail("pessoa@example.com", "Assunto", "Mensagem");

        var mensagem = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(mensagem.capture());
        assertEquals("noreply@example.com", mensagem.getValue().getFrom());
        assertEquals("pessoa@example.com", mensagem.getValue().getTo()[0]);
        assertEquals("Assunto", mensagem.getValue().getSubject());
        assertEquals("Mensagem", mensagem.getValue().getText());
    }

    @Test
    void propagaFalhaDoProvedorDeEmail() {
        JavaMailSender sender = mock(JavaMailSender.class);
        RuntimeException failure = new RuntimeException("SMTP indisponível");
        doThrow(failure).when(sender).send(any(SimpleMailMessage.class));

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> new EmailService(sender, "noreply@example.com")
                        .enviarEmail("pessoa@example.com", "Assunto", "Mensagem"));

        assertEquals(failure, thrown);
    }
}
