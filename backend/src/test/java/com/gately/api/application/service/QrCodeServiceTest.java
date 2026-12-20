package com.gately.api.application.service;

import com.gately.api.domain.exception.BadRequestException;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QrCodeServiceTest {

    private final QrCodeService qrCodeService = new QrCodeService();

    @Test
    void shouldGenerateNonEmptyValidPngBytesDecodableBackToOriginalToken() throws Exception {
        String token = "GTL-qr-roundtrip-token-987654321";

        byte[] png = qrCodeService.generatePng(token);

        assertThat(png).isNotNull();
        assertThat(png.length).isGreaterThan(100);
        // Assinatura mágica PNG: 89 50 4E 47 0D 0A 1A 0A
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(png[1]).isEqualTo((byte) 0x50);
        assertThat(png[2]).isEqualTo((byte) 0x4E);
        assertThat(png[3]).isEqualTo((byte) 0x47);

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isEqualTo(QrCodeService.DEFAULT_SIZE);
        assertThat(image.getHeight()).isEqualTo(QrCodeService.DEFAULT_SIZE);

        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
        Result decoded = new MultiFormatReader().decode(bitmap);
        assertThat(decoded.getText()).isEqualTo(token);
    }

    @Test
    void shouldRejectBlankContentOrInvalidDimensions() {
        assertThatThrownBy(() -> qrCodeService.generatePng("   "))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> qrCodeService.generatePng(null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> qrCodeService.generatePng("GTL-token", 0, 200))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> qrCodeService.generatePng("GTL-token", 200, -10))
                .isInstanceOf(BadRequestException.class);
    }
}