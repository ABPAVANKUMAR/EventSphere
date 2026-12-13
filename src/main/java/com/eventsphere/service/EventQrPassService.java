package com.eventsphere.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Signed event check-in passes. The QR payload is a registration reference plus an
 * HMAC token; the token is not a credential by itself and is verified server-side
 * against the registration before any attendance is recorded.
 */
@Service
public class EventQrPassService {

    private static final Logger log = LoggerFactory.getLogger(EventQrPassService.class);

    private final String secret;
    private final CertificateQrService qr;

    public EventQrPassService(@Value("${event.qr-secret:}") String configuredSecret, CertificateQrService qr) {
        this.qr = qr;
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            this.secret = configuredSecret;
        } else {
            byte[] generated = new byte[32];
            new SecureRandom().nextBytes(generated);
            this.secret = HexFormat.of().formatHex(generated);
            log.warn("EVENT_QR_SECRET is not set; generated an ephemeral QR signing secret valid for this process only.");
        }
    }

    public String passCode(String reference) {
        return reference + "." + tokenFor(reference);
    }

    public String tokenFor(String reference) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(("ESQR:" + reference).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not sign event pass", ex);
        }
    }

    public boolean verify(String passCode) {
        if (passCode == null) return false;
        int dot = passCode.indexOf('.');
        if (dot <= 0 || dot == passCode.length() - 1) return false;
        String reference = passCode.substring(0, dot);
        String presented = passCode.substring(dot + 1);
        String expected = tokenFor(reference);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                presented.getBytes(StandardCharsets.UTF_8));
    }

    public String referenceOf(String passCode) {
        if (passCode == null) return null;
        int dot = passCode.indexOf('.');
        return dot > 0 ? passCode.substring(0, dot) : null;
    }

    public String passQrDataUri(String reference) {
        return qr.qrDataUri(passCode(reference));
    }
}
