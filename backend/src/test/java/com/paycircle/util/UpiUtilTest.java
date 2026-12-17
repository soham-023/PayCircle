package com.paycircle.util;

import com.paycircle.dto.UpiPaymentDetailsResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class UpiUtilTest {

    @Test
    @DisplayName("Builds an NPCI UPI URI with amount scaled to two decimals")
    void buildsStandardUri() {
        String uri = UpiUtil.generateUpiUri("soham@okaxis", "Soham", new BigDecimal("250.5"), "Dinner");
        assertEquals("upi://pay?pa=soham@okaxis&pn=Soham&am=250.50&tn=Dinner&cu=INR", uri);
    }

    @Test
    @DisplayName("Encodes spaces as %20, not '+'")
    void encodesSpacesAsPercent20() {
        String uri = UpiUtil.generateUpiUri("soham@okaxis", "Soham Chintawar", BigDecimal.TEN, "Goa trip fuel");
        assertTrue(uri.contains("pn=Soham%20Chintawar"), uri);
        assertTrue(uri.contains("tn=Goa%20trip%20fuel"), uri);
        assertFalse(uri.contains("+"), uri);
    }

    @Test
    @DisplayName("Escapes reserved characters in the note")
    void escapesReservedCharacters() {
        String uri = UpiUtil.generateUpiUri("soham@okaxis", "Soham", BigDecimal.ONE, "Rent & WiFi");
        assertTrue(uri.contains("tn=Rent%20%26%20WiFi"), uri);
    }

    @Test
    @DisplayName("Falls back to defaults for blank name and note")
    void defaultsForBlankFields() {
        String uri = UpiUtil.generateUpiUri("soham@okaxis", "  ", null, null);
        assertEquals("upi://pay?pa=soham@okaxis&pn=Payee&tn=PayCircle%20Payment&cu=INR", uri);
    }

    @Test
    @DisplayName("Returns null when the UPI id is missing")
    void nullForMissingUpiId() {
        assertNull(UpiUtil.generateUpiUri(null, "Soham", BigDecimal.ONE, "x"));
        assertNull(UpiUtil.generateUpiUri("   ", "Soham", BigDecimal.ONE, "x"));
        assertNull(UpiUtil.buildPaymentDetails(null, "Soham", BigDecimal.ONE, "x"));
    }

    @Test
    @DisplayName("Builds app-specific intents sharing the same query")
    void buildsAppIntents() {
        UpiPaymentDetailsResponse details = UpiUtil.buildPaymentDetails("soham@okaxis", "Soham", new BigDecimal("99.999"), "Tea");
        assertNotNull(details);
        String query = "pa=soham@okaxis&pn=Soham&am=100.00&tn=Tea&cu=INR";
        assertEquals("upi://pay?" + query, details.getUpiUri());
        assertEquals("tez://upi/pay?" + query, details.getGpayUri());
        assertEquals("phonepe://pay?" + query, details.getPhonepeUri());
        assertEquals("paytmmp://pay?" + query, details.getPaytmUri());
        assertEquals(new BigDecimal("100.00"), details.getAmount());
    }

    @ParameterizedTest
    @ValueSource(strings = {"soham@okaxis", "9876543210@ybl", "first.last-1@paytm", "a_b@upi"})
    @DisplayName("Accepts valid VPAs")
    void acceptsValidVpas(String vpa) {
        assertTrue(UpiUtil.isValidUpiId(vpa));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "soham", "@okaxis", "soham@", "so ham@okaxis", "soham@ok axis", "soham@@okaxis", "x@1bank"})
    @DisplayName("Rejects malformed VPAs")
    void rejectsInvalidVpas(String vpa) {
        assertFalse(UpiUtil.isValidUpiId(vpa));
        assertNull(UpiUtil.generateUpiUri(vpa, "Soham", BigDecimal.ONE, "x"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "0.004", "-25"})
    @DisplayName("Leaves the amount out when it is zero or negative")
    void omitsNonPositiveAmount(String amount) {
        String uri = UpiUtil.generateUpiUri("soham@okaxis", "Soham", new BigDecimal(amount), "Tea");
        assertEquals("upi://pay?pa=soham@okaxis&pn=Soham&tn=Tea&cu=INR", uri);
    }

    @Test
    @DisplayName("Keeps the smallest payable amount")
    void keepsOnePaisa() {
        String uri = UpiUtil.generateUpiUri("soham@okaxis", "Soham", new BigDecimal("0.005"), "Tea");
        assertTrue(uri.contains("&am=0.01&"), uri);
    }

    @Test
    @DisplayName("Caps long notes at 50 characters")
    void capsLongNotes() {
        String longNote = "Goa trip ".repeat(10);
        String uri = UpiUtil.generateUpiUri("soham@okaxis", "Soham", BigDecimal.TEN, longNote);
        String tn = uri.substring(uri.indexOf("tn=") + 3, uri.indexOf("&cu="));
        String decoded = java.net.URLDecoder.decode(tn, java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(decoded.length() <= UpiUtil.MAX_NOTE_LENGTH, decoded);
        assertTrue(longNote.startsWith(decoded), decoded);
    }

    @Test
    @DisplayName("Never splits an emoji when shortening a note")
    void truncatesOnCodePoints() {
        String note = "a".repeat(49) + "\uD83C\uDF55pizza";
        String cut = UpiUtil.truncateNote(note);
        assertEquals(UpiUtil.MAX_NOTE_LENGTH, cut.codePointCount(0, cut.length()));
        assertTrue(cut.endsWith("\uD83C\uDF55"), cut);
    }
}
