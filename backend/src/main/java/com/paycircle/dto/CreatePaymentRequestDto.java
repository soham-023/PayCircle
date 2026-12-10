package com.paycircle.dto;

import jakarta.validation.constraints.Digits;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePaymentRequestDto {

    private String recipientPhone;

    private Long recipientId;

    private Long groupId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 10, fraction = 2, message = "Amount can have at most 10 digits and 2 decimal places")
    private BigDecimal amount;

    // Kept under 255 so the auto-generated settlement note ("Settled via PayCircle Request #id - note") still fits its column.
    @Size(max = 200, message = "Note must be at most 200 characters")
    private String note;
}
