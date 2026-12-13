package com.eventsphere.service;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CertificateQrServiceTest {

    @Test
    void generatesPngDataUriForReference() {
        String uri = new CertificateQrService().verificationQrDataUri("CERT-TEST-123");
        assertNotNull(uri);
        assertTrue(uri.startsWith("data:image/png;base64,"), uri);
        byte[] png = Base64.getDecoder().decode(uri.substring("data:image/png;base64,".length()));
        assertTrue(png.length > 100);
        assertTrue((png[0] & 0xff) == 0x89 && png[1] == 'P' && png[2] == 'N' && png[3] == 'G');
    }
}
