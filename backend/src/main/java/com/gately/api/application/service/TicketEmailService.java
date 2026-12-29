package com.gately.api.application.service;

import com.gately.api.application.event.TicketIssuedEvent;
import com.gately.api.config.AsyncConfig;
import com.gately.api.config.MailProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class TicketEmailService {

    private static final Logger log = LoggerFactory.getLogger(TicketEmailService.class);
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm").withZone(ZoneId.of("America/Sao_Paulo"));

    private final JavaMailSender mailSender;
    private final QrCodeService qrCodeService;
    private final MailProperties mailProperties;

    public TicketEmailService(
            JavaMailSender mailSender,
            QrCodeService qrCodeService,
            MailProperties mailProperties
    ) {
        this.mailSender = mailSender;
        this.qrCodeService = qrCodeService;
        this.mailProperties = mailProperties;
    }

    @Async(AsyncConfig.TICKET_EMAIL_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTicketIssued(TicketIssuedEvent event) {
        sendTicketEmail(event);
    }

    @Async(AsyncConfig.TICKET_EMAIL_EXECUTOR)
    public void sendTicketEmail(TicketIssuedEvent event) {
        try {
            byte[] qrCodePng = qrCodeService.generatePng(event.qrToken());
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());

            helper.setFrom(mailProperties.from());
            helper.setTo(event.participantEmail());
            helper.setSubject(sanitizeHeader("Seu ingresso Gately: " + event.eventTitle()));
            helper.setText(buildHtmlBody(event), true);
            helper.addAttachment("ingresso-gately.png", new ByteArrayResource(qrCodePng), "image/png");

            mailSender.send(message);
            log.info("E-mail de ingresso enviado de forma assíncrona para {} (inscrição={})",
                    maskEmail(event.participantEmail()), event.registrationId());
        } catch (MailException | MessagingException ex) {
            log.warn("Não foi possível enviar o e-mail do ingresso para {} (inscrição={}): {}",
                    maskEmail(event.participantEmail()), event.registrationId(), ex.getMessage());
        }
    }

    private String buildHtmlBody(TicketIssuedEvent event) {
        return """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; color: #1e293b;">
                    <h2 style="color: #4f46e5;">Inscrição confirmada no Gately!</h2>
                    <p>Olá, <strong>%s</strong>!</p>
                    <p>Sua vaga no evento <strong>%s</strong> está garantida.</p>
                    <ul>
                        <li><strong>Lote:</strong> %s</li>
                        <li><strong>Local:</strong> %s</li>
                        <li><strong>Início:</strong> %s (horário de Brasília)</li>
                    </ul>
                    <p>O QR Code do seu ingresso segue anexado a este e-mail. Apresente-o na portaria para realizar seu check-in instantâneo.</p>
                    <p style="font-size: 12px; color: #64748b;">Código de inscrição: %s</p>
                </div>
                """.formatted(
                escapeHtml(event.participantName()),
                escapeHtml(event.eventTitle()),
                escapeHtml(event.batchName()),
                escapeHtml(event.eventLocation()),
                DATE_FORMATTER.format(event.eventStartsAt()),
                event.registrationId()
        );
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    String sanitizeHeader(String value) {
        if (value == null) return "";
        return value.replaceAll("[\\r\\n]+", " ").trim();
    }

    String maskEmail(String email) {
        if (email == null || email.isBlank()) return "***";
        int at = email.indexOf('@');
        if (at <= 1) return "***" + (at >= 0 ? email.substring(at) : "");
        return email.charAt(0) + "***" + email.substring(at);
    }
}