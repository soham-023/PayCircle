package com.paycircle.dto;

import jakarta.validation.constraints.Digits;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExpenseSplitRequest {

    @NotNull(message = "User ID is required for split")
    private Long userId;

    @Digits(integer = 10, fraction = 2, message = "Amount can have at most 10 digits and 2 decimal places")
    private BigDecimal amount;

    private BigDecimal percentage;

    private Integer shares;
}
