package com.eventsphere.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventQrPassServiceTest {

    private final EventQrPassService service = new EventQrPassService("test-secret-value", new CertificateQrService());

    @Test
    void signedPassCodeVerifies() {
        String code = service.passCode("REG-ABC-123");
        assertTrue(service.verify(code));
        assertEquals("REG-ABC-123", service.referenceOf(code));
    }

    @Test
    void tamperedAndForeignPassCodesFail() {
        String code = service.passCode("REG-ABC-123");
        assertFalse(service.verify(code + "x"));
        assertFalse(service.verify("REG-ABC-123.invalidsignature"));
        assertFalse(service.verify("REG-ABC-123"));
        assertFalse(service.verify(null));
        EventQrPassService other = new EventQrPassService("different-secret", new CertificateQrService());
        assertFalse(other.verify(code));
    }

    @Test
    void qrImageIsGeneratedFromSignedCode() {
        String uri = service.passQrDataUri("REG-ABC-123");
        assertTrue(uri.startsWith("data:image/png;base64,"));
    }
}
