package com.gately.api.application.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SafeHttpUrlValidatorTest {

    private final SafeHttpUrlValidator validator = new SafeHttpUrlValidator();

    @Test
    void shouldAllowNullOrBlankOrValidPublicHttpUrls() {
        assertThat(validator.isValid(null, null)).isTrue();
        assertThat(validator.isValid("", null)).isTrue();
        assertThat(validator.isValid("   ", null)).isTrue();
        assertThat(validator.isValid("https://images.unsplash.com/photo-1540575467063-178a50c2df87", null)).isTrue();
        assertThat(validator.isValid("http://cdn.gately.app/banner.png", null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "file:///etc/passwd",
            "ftp://example.com/image.png",
            "https://user:pass@example.com/banner.png",
            "http://localhost:8080/internal",
            "http://sub.localhost/test",
            "http://metadata.internal/latest",
            "http://printer.local/image.png",
            "http://127.0.0.1/secret",
            "http://169.254.169.254/latest/meta-data/",
            "http://192.168.1.10/admin",
            "http://10.0.0.1/internal",
            "http://172.16.0.1/internal",
            "http://0.0.0.0/internal",
            "http://[::1]/internal",
            "https://example.com/a\r\nHeader:Injected"
    })
    void shouldRejectUnsafeOrPrivateUrls(String url) {
        assertThat(validator.isValid(url, null)).isFalse();
    }
}
