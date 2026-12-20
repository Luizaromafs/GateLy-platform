package com.gately.api.application.service;

import com.gately.api.domain.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QrCodeServiceTest {

    private final QrCodeService qrCodeService = new QrCodeService();

    @Test
    void shouldGenerateValidNonEmptyPngBytes() {
        byte[] png = qrCodeService.generatePng("GTL-sample-qr-token-12345");

        assertThat(png).isNotNull();
        assertThat(png.length).isGreaterThan(100);
        // Assinatura mágica de arquivo PNG: 89 50 4E 47 0D 0A 1A 0A
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(png[1]).isEqualTo((byte) 0x50);
        assertThat(png[2]).isEqualTo((byte) 0x4E);
        assertThat(png[3]).isEqualTo((byte) 0x47);
    }

    @Test
    void shouldRejectBlankContent() {
        assertThatThrownBy(() -> qrCodeService.generatePng("   "))
                .isInstanceOf(BadRequestException.class);
    }
}