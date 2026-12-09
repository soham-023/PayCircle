package com.paycircle.dto;

import com.paycircle.enums.GroupCategory;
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

class PaymentAndGroupRequestValidationTest {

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
    void paymentRequestAcceptsNoteUpToLimit() {
        CreatePaymentRequestDto request = CreatePaymentRequestDto.builder()
                .recipientPhone("+919876543211")
                .amount(new BigDecimal("250.50"))
                .note("n".repeat(200))
                .build();

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void paymentRequestRejectsOverlongNoteAndZeroAmount() {
        CreatePaymentRequestDto request = CreatePaymentRequestDto.builder()
                .recipientPhone("+919876543211")
                .amount(BigDecimal.ZERO)
                .note("n".repeat(201))
                .build();

        assertThat(invalidFields(validator.validate(request))).containsExactlyInAnyOrder("amount", "note");
    }

    @Test
    void settlementRejectsOverlongReferenceAndNotes() {
        RecordSettlementRequest request = RecordSettlementRequest.builder()
                .receiverId(2L)
                .amount(new BigDecimal("100"))
                .paymentMethod(PaymentMethod.UPI)
                .transactionReference("r".repeat(101))
                .notes("n".repeat(256))
                .build();

        assertThat(invalidFields(validator.validate(request)))
                .containsExactlyInAnyOrder("transactionReference", "notes");
    }

    @Test
    void groupRejectsOverlongDescription() {
        CreateGroupRequest request = CreateGroupRequest.builder()
                .name("Goa Trip")
                .category(GroupCategory.values()[0])
                .description("d".repeat(256))
                .build();

        assertThat(invalidFields(validator.validate(request))).containsExactly("description");
    }

    @Test
    void addMemberRequiresWellFormedPhone() {
        AddMemberRequest valid = AddMemberRequest.builder().phone("+919876543212").build();
        AddMemberRequest letters = AddMemberRequest.builder().phone("call-me-maybe").build();
        AddMemberRequest tooShort = AddMemberRequest.builder().phone("12345").build();

        assertThat(validator.validate(valid)).isEmpty();
        assertThat(invalidFields(validator.validate(letters))).containsExactly("phone");
        assertThat(invalidFields(validator.validate(tooShort))).containsExactly("phone");
    }
}
