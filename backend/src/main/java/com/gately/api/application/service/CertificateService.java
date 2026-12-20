package com.gately.api.application.service;

import com.gately.api.domain.model.CheckIn;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.Registration;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class CertificateService {

    private static final ZoneId BRAZIL_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm").withZone(BRAZIL_ZONE);
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(BRAZIL_ZONE);

    public byte[] generateCertificatePdf(Registration registration, CheckIn checkIn) {
        Event event = registration.getBatch().getEvent();

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4.rotate(), 64, 64, 60, 60);
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            document.open();

            drawBorder(writer, document.getPageSize());

            Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14f, new Color(79, 70, 229));
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 30f, new Color(15, 23, 42));
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 14f, new Color(71, 85, 105));
            Font participantFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 26f, new Color(30, 41, 59));
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 14f, new Color(51, 65, 85));
            Font eventFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18f, new Color(79, 70, 229));
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 10f, new Color(100, 116, 139));

            Paragraph brand = new Paragraph("GATELY  •  CERTIFICADO DIGITAL", brandFont);
            brand.setAlignment(Element.ALIGN_CENTER);
            brand.setSpacingBefore(18);
            document.add(brand);

            Paragraph title = new Paragraph("CERTIFICADO DE PARTICIPAÇÃO", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingBefore(16);
            title.setSpacingAfter(24);
            document.add(title);

            Paragraph intro = new Paragraph("Certificamos para os devidos fins que", subtitleFont);
            intro.setAlignment(Element.ALIGN_CENTER);
            document.add(intro);

            Paragraph participant = new Paragraph(registration.getParticipant().getName(), participantFont);
            participant.setAlignment(Element.ALIGN_CENTER);
            participant.setSpacingBefore(14);
            participant.setSpacingAfter(14);
            document.add(participant);

            Paragraph participatedText = new Paragraph("participou com presença confirmada do evento", bodyFont);
            participatedText.setAlignment(Element.ALIGN_CENTER);
            document.add(participatedText);

            Paragraph eventTitle = new Paragraph(event.getTitle(), eventFont);
            eventTitle.setAlignment(Element.ALIGN_CENTER);
            eventTitle.setSpacingBefore(12);
            eventTitle.setSpacingAfter(12);
            document.add(eventTitle);

            String detailsLine = String.format(
                    "Realizado em %s no dia %s • Lote: %s",
                    event.getLocation(),
                    DATE_FORMATTER.format(event.getStartsAt()),
                    registration.getBatch().getName()
            );
            Paragraph details = new Paragraph(detailsLine, bodyFont);
            details.setAlignment(Element.ALIGN_CENTER);
            details.setSpacingAfter(28);
            document.add(details);

            String verificationLine = String.format(
                    "Check-in confirmado em %s (horário de Brasília)  |  Código do ingresso: %s",
                    DATE_TIME_FORMATTER.format(checkIn.getCheckedInAt()),
                    registration.getId()
            );
            Paragraph footer = new Paragraph(verificationLine, footerFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(24);
            document.add(footer);

            document.close();
            return baos.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Falha ao gerar o certificado em PDF.", ex);
        }
    }

    private void drawBorder(PdfWriter writer, Rectangle pageSize) {
        PdfContentByte canvas = writer.getDirectContent();
        canvas.saveState();
        canvas.setColorStroke(new Color(79, 70, 229));
        canvas.setLineWidth(3f);
        canvas.rectangle(28, 28, pageSize.getWidth() - 56, pageSize.getHeight() - 56);
        canvas.stroke();

        canvas.setColorStroke(new Color(203, 213, 225));
        canvas.setLineWidth(1f);
        canvas.rectangle(36, 36, pageSize.getWidth() - 72, pageSize.getHeight() - 72);
        canvas.stroke();
        canvas.restoreState();
    }
}