package com.paycircle.dto;

import com.paycircle.enums.ExpenseCategory;
import com.paycircle.enums.RecurringFrequency;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class BudgetAndRecurringRequestValidationTest {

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

    private static CreateBudgetRequest validBudget() {
        return CreateBudgetRequest.builder()
                .limitAmount(new BigDecimal("5000"))
                .month(12)
                .year(2026)
                .build();
    }

    private static CreateRecurringExpenseRequest validRecurring() {
        return CreateRecurringExpenseRequest.builder()
                .groupId(1L)
                .title("WiFi bill")
                .amount(new BigDecimal("999"))
                .category(ExpenseCategory.values()[0])
                .frequency(RecurringFrequency.values()[0])
                .nextDueDate(LocalDate.of(2027, 1, 1))
                .build();
    }

    @Test
    void validBudgetPassesWithDefaultThreshold() {
        CreateBudgetRequest request = validBudget();
        assertThat(request.getAlertThresholdPercent()).isEqualTo(80);
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void budgetRejectsThresholdOutsideOneToHundred() {
        CreateBudgetRequest tooHigh = validBudget();
        tooHigh.setAlertThresholdPercent(150);
        CreateBudgetRequest zero = validBudget();
        zero.setAlertThresholdPercent(0);

        assertThat(invalidFields(validator.validate(tooHigh))).containsExactly("alertThresholdPercent");
        assertThat(invalidFields(validator.validate(zero))).containsExactly("alertThresholdPercent");
    }

    @Test
    void budgetRejectsInvalidMonthAndYear() {
        CreateBudgetRequest request = validBudget();
        request.setMonth(13);
        request.setYear(2019);

        assertThat(invalidFields(validator.validate(request))).containsExactlyInAnyOrder("month", "year");
    }

    @Test
    void budgetRejectsNonPositiveLimit() {
        CreateBudgetRequest request = validBudget();
        request.setLimitAmount(BigDecimal.ZERO);

        assertThat(invalidFields(validator.validate(request))).containsExactly("limitAmount");
    }

    @Test
    void validRecurringExpensePasses() {
        assertThat(validator.validate(validRecurring())).isEmpty();
    }

    @Test
    void recurringExpenseRejectsOverlongTitle() {
        CreateRecurringExpenseRequest request = validRecurring();
        request.setTitle("x".repeat(101));

        assertThat(invalidFields(validator.validate(request))).containsExactly("title");
    }
}
