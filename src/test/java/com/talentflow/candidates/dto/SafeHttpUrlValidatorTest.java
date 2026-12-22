package com.talentflow.candidates.dto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SafeHttpUrlValidatorTest {

    private final SafeHttpUrlValidator validator = new SafeHttpUrlValidator();

    @Test
    void allowsNullOrBlank() {
        assertThat(validator.isValid(null, null)).isTrue();
        assertThat(validator.isValid("", null)).isTrue();
        assertThat(validator.isValid("   ", null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com/resume.pdf",
            "http://cdn.talentflow.io/files/abc-123.pdf",
            "https://drive.google.com/file/d/12345/view?usp=sharing"
    })
    void allowsValidHttpAndHttpsUrls(String url) {
        assertThat(validator.isValid(url, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:alert(1)",
            "ftp://example.com/resume.pdf",
            "data:text/html,<script>alert(1)</script>",
            "not-a-url",
            "https:///missing-host",
            "http://example.com/with spaces"
    })
    void rejectsUnsafeOrMalformedUrls(String url) {
        assertThat(validator.isValid(url, null)).isFalse();
    }
}
