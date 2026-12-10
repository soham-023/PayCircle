package com.paycircle.dto;

import jakarta.validation.constraints.Digits;

import com.paycircle.enums.ExpenseCategory;
import com.paycircle.enums.RecurringFrequency;
import com.paycircle.enums.SplitType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRecurringExpenseRequest {

    @NotNull(message = "Group ID is required")
    private Long groupId;

    @NotBlank(message = "Title is required")
    @Size(max = 100, message = "Title must be at most 100 characters")
    private String title;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 10, fraction = 2, message = "Amount can have at most 10 digits and 2 decimal places")
    private BigDecimal amount;

    @NotNull(message = "Category is required")
    private ExpenseCategory category;

    @NotNull(message = "Frequency is required")
    private RecurringFrequency frequency;

    @Builder.Default
    private SplitType splitType = SplitType.EQUAL;

    @NotNull(message = "Next due date is required")
    private LocalDate nextDueDate;
}
