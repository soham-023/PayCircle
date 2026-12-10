package com.paycircle.dto;

import com.paycircle.enums.PaymentMethod;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class AmountPrecisionValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static <T> Set<String> invalidFields(Set<ConstraintViolation<T>> violations) {
        return violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    @Test
    void paymentRequestAcceptsTwoDecimalPlaces() {
        CreatePaymentRequestDto request = CreatePaymentRequestDto.builder()
                .recipientPhone("+919876543211")
                .amount(new BigDecimal("99.99"))
                .build();
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void paymentRequestRejectsThreeDecimalPlaces() {
        CreatePaymentRequestDto request = CreatePaymentRequestDto.builder()
                .recipientPhone("+919876543211")
                .amount(new BigDecimal("10.005"))
                .build();
        assertThat(invalidFields(validator.validate(request))).containsExactly("amount");
    }

    @Test
    void settlementRejectsAmountBeyondColumnPrecision() {
        RecordSettlementRequest request = RecordSettlementRequest.builder()
                .receiverId(2L)
                .amount(new BigDecimal("12345678901.00"))
                .paymentMethod(PaymentMethod.values()[0])
                .build();
        assertThat(invalidFields(validator.validate(request))).containsExactly("amount");
    }

    @Test
    void settlementAcceptsLargestAllowedAmount() {
        RecordSettlementRequest request = RecordSettlementRequest.builder()
                .receiverId(2L)
                .amount(new BigDecimal("9999999999.99"))
                .paymentMethod(PaymentMethod.values()[0])
                .build();
        assertThat(validator.validate(request)).isEmpty();
    }
}
