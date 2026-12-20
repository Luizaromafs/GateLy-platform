package com.gately.api.application.service;

import com.gately.api.application.event.TicketIssuedEvent;
import com.gately.api.config.MailProperties;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketEmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private QrCodeService qrCodeService;

    private TicketEmailService ticketEmailService;

    @BeforeEach
    void setUp() {
        ticketEmailService = new TicketEmailService(
                mailSender,
                qrCodeService,
                new MailProperties("no-reply@gately.app")
        );
    }

    @Test
    void shouldSendTicketEmailWithQrCodeAttachment() {
        TicketIssuedEvent event = new TicketIssuedEvent(
                UUID.randomUUID(),
                "Ana <Silva>",
                "ana@gately.app",
                "Gately Summit",
                "São Paulo",
                Instant.now(),
                "1º Lote",
                "GTL-token-123"
        );

        MimeMessage mimeMessage = new MimeMessage(Session.getDefaultInstance(new Properties()));
        when(qrCodeService.generatePng("GTL-token-123")).thenReturn(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        ticketEmailService.onTicketIssued(event);

        verify(qrCodeService).generatePng("GTL-token-123");
        verify(mailSender).send(mimeMessage);
    }

    @Test
    void shouldHandleMailExceptionGracefullyWithoutThrowing() {
        TicketIssuedEvent event = new TicketIssuedEvent(
                UUID.randomUUID(),
                "Ana",
                "ana@gately.app",
                "Gately Summit",
                "São Paulo",
                Instant.now(),
                "1º Lote",
                "GTL-token-456"
        );

        MimeMessage mimeMessage = new MimeMessage(Session.getDefaultInstance(new Properties()));
        when(qrCodeService.generatePng("GTL-token-456")).thenReturn(new byte[]{1, 2, 3});
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP indisponível")).when(mailSender).send(any(MimeMessage.class));

        assertThatCode(() -> ticketEmailService.sendTicketEmail(event)).doesNotThrowAnyException();
    }
}