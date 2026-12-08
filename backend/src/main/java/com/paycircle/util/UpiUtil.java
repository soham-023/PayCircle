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
        String safeAmount = amount != null ? amount.setScale(2, RoundingMode.HALF_UP).toPlainString() : "0.00";
        String safeNote = encode(note != null && !note.isBlank() ? note.trim() : "PayCircle Payment");

        return String.format("upi://pay?pa=%s&pn=%s&am=%s&tn=%s&cu=INR", safeUpiId, safeName, safeAmount, safeNote);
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
