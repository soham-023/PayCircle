package com.paycircle.util;

import com.paycircle.dto.UpiPaymentDetailsResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public class UpiUtil {

    /** NPCI VPA format: handle@psp, e.g. soham@okaxis or 9876543210@ybl. */
    private static final Pattern VPA_PATTERN = Pattern.compile("^[a-zA-Z0-9.\\-_]{2,256}@[a-zA-Z][a-zA-Z0-9]{1,64}$");

    /** Several UPI apps cut or reject long "tn" values, so notes are capped at this many characters. */
    public static final int MAX_NOTE_LENGTH = 50;

    private UpiUtil() {
    }

    /**
     * Returns true when the value looks like a valid UPI virtual payment address.
     */
    public static boolean isValidUpiId(String upiId) {
        return upiId != null && VPA_PATTERN.matcher(upiId.trim()).matches();
    }

    /**
     * Generates standard NPCI UPI URI string.
     * upi://pay?pa={upiId}&pn={name}&am={amount}&tn={note}&cu=INR
     */
    public static String generateUpiUri(String upiId, String payeeName, BigDecimal amount, String note) {
        if (!isValidUpiId(upiId)) {
            return null;
        }

        String safeUpiId = encode(upiId.trim());
        String safeName = encode(payeeName != null && !payeeName.isBlank() ? payeeName.trim() : "Payee");
        String safeNote = encode(truncateNote(note != null && !note.isBlank() ? note.trim() : "PayCircle Payment"));

        // A missing or non-positive amount leaves "am" out, so the payer's UPI app asks for it
        // instead of rejecting a zero-rupee request.
        String amountParam = isPayableAmount(amount)
                ? "&am=" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString()
                : "";

        return String.format("upi://pay?pa=%s&pn=%s%s&tn=%s&cu=INR", safeUpiId, safeName, amountParam, safeNote);
    }

    /** Shortens a note to {@link #MAX_NOTE_LENGTH} code points without splitting an emoji or surrogate pair. */
    static String truncateNote(String note) {
        if (note.codePointCount(0, note.length()) <= MAX_NOTE_LENGTH) {
            return note;
        }
        int end = note.offsetByCodePoints(0, MAX_NOTE_LENGTH);
        return note.substring(0, end).trim();
    }

    private static boolean isPayableAmount(BigDecimal amount) {
        return amount != null && amount.setScale(2, RoundingMode.HALF_UP).signum() > 0;
    }

    /**
     * Percent-encodes a UPI query value. URLEncoder uses '+' for spaces (form encoding),
     * which several UPI apps display literally, so spaces are emitted as %20 instead.
     * '@' is kept readable because it is part of every VPA.
     */
    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("%40", "@");
    }

    public static UpiPaymentDetailsResponse buildPaymentDetails(String upiId, String payeeName, BigDecimal amount, String note) {
        String baseUri = generateUpiUri(upiId, payeeName, amount, note);
        if (baseUri == null) {
            return null;
        }

        String queryParams = baseUri.substring("upi://pay?".length());

        return UpiPaymentDetailsResponse.builder()
                .payeeUpiId(upiId)
                .payeeName(payeeName)
                .amount(amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .transactionNote(note)
                .upiUri(baseUri)
                .gpayUri("tez://upi/pay?" + queryParams)
                .phonepeUri("phonepe://pay?" + queryParams)
                .paytmUri("paytmmp://pay?" + queryParams)
                .build();
    }
}
