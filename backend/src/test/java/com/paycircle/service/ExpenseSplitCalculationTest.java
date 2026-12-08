package com.paycircle.service;

import com.paycircle.dto.ExpenseSplitRequest;
import com.paycircle.entity.Expense;
import com.paycircle.entity.ExpenseSplit;
import com.paycircle.entity.User;
import com.paycircle.enums.SplitType;
import com.paycircle.exception.BadRequestException;
import com.paycircle.exception.ResourceNotFoundException;
import com.paycircle.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the four split strategies in {@link ExpenseService}.
 * The key invariant: splits always add up to the expense total, to the paisa.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExpenseSplitCalculationTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ExpenseService expenseService;

    private final Expense expense = new Expense();

    @BeforeEach
    void stubUsers() {
        when(userRepository.findById(anyLong())).thenAnswer(inv -> {
            User u = new User();
            u.setId(inv.getArgument(0));
            return Optional.of(u);
        });
    }

    @SuppressWarnings("unchecked")
    private List<ExpenseSplit> split(String total, SplitType type, List<ExpenseSplitRequest> requests) {
        return (List<ExpenseSplit>) ReflectionTestUtils.invokeMethod(
                expenseService, "calculateSplits", expense, requests, new BigDecimal(total), type);
    }

    private static BigDecimal sum(List<ExpenseSplit> splits) {
        return splits.stream().map(ExpenseSplit::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static ExpenseSplitRequest member(long id) {
        return ExpenseSplitRequest.builder().userId(id).build();
    }

    @Test
    @DisplayName("EQUAL: ₹100 over 3 gives 33.34 / 33.33 / 33.33")
    void equalSplitDistributesRemainderPaise() {
        List<ExpenseSplit> splits = split("100.00", SplitType.EQUAL, List.of(member(1), member(2), member(3)));

        assertEquals(new BigDecimal("33.34"), splits.get(0).getAmount());
        assertEquals(new BigDecimal("33.33"), splits.get(1).getAmount());
        assertEquals(new BigDecimal("33.33"), splits.get(2).getAmount());
        assertEquals(new BigDecimal("100.00"), sum(splits));
    }

    @Test
    @DisplayName("EQUAL: ₹0.05 over 7 still sums exactly")
    void equalSplitTinyAmount() {
        List<ExpenseSplit> splits = split("0.05", SplitType.EQUAL,
                List.of(member(1), member(2), member(3), member(4), member(5), member(6), member(7)));
        assertEquals(new BigDecimal("0.05"), sum(splits));
        assertEquals(5, splits.stream().filter(s -> s.getAmount().signum() > 0).count());
    }

    @Test
    @DisplayName("EXACT: accepts amounts that match the total")
    void exactSplitMatchingTotal() {
        List<ExpenseSplit> splits = split("500.00", SplitType.EXACT, List.of(
                ExpenseSplitRequest.builder().userId(1L).amount(new BigDecimal("300")).build(),
                ExpenseSplitRequest.builder().userId(2L).amount(new BigDecimal("200")).build()));
        assertEquals(new BigDecimal("500.00"), sum(splits));
    }

    @Test
    @DisplayName("EXACT: rejects amounts that do not add up")
    void exactSplitMismatch() {
        assertThrows(BadRequestException.class, () -> split("500.00", SplitType.EXACT, List.of(
                ExpenseSplitRequest.builder().userId(1L).amount(new BigDecimal("300")).build(),
                ExpenseSplitRequest.builder().userId(2L).amount(new BigDecimal("150")).build())));
    }

    @Test
    @DisplayName("EXACT: rejects a missing or negative amount")
    void exactSplitMissingAmount() {
        assertThrows(BadRequestException.class, () -> split("100.00", SplitType.EXACT, List.of(member(1))));
        assertThrows(BadRequestException.class, () -> split("100.00", SplitType.EXACT, List.of(
                ExpenseSplitRequest.builder().userId(1L).amount(new BigDecimal("-1")).build())));
    }

    @Test
    @DisplayName("PERCENTAGE: thirds of ₹1000 sum exactly with the last member absorbing rounding")
    void percentageSplitThirds() {
        BigDecimal third = new BigDecimal("33.33");
        List<ExpenseSplit> splits = split("1000.00", SplitType.PERCENTAGE, List.of(
                ExpenseSplitRequest.builder().userId(1L).percentage(third).build(),
                ExpenseSplitRequest.builder().userId(2L).percentage(third).build(),
                ExpenseSplitRequest.builder().userId(3L).percentage(new BigDecimal("33.34")).build()));

        assertEquals(new BigDecimal("333.30"), splits.get(0).getAmount());
        assertEquals(new BigDecimal("333.40"), splits.get(2).getAmount());
        assertEquals(new BigDecimal("1000.00"), sum(splits));
    }

    @Test
    @DisplayName("PERCENTAGE: rejects totals other than 100%")
    void percentageSplitNotHundred() {
        assertThrows(BadRequestException.class, () -> split("100.00", SplitType.PERCENTAGE, List.of(
                ExpenseSplitRequest.builder().userId(1L).percentage(new BigDecimal("60")).build(),
                ExpenseSplitRequest.builder().userId(2L).percentage(new BigDecimal("30")).build())));
    }

    @Test
    @DisplayName("SHARES: 2:1:1 of ₹999.99 sums exactly")
    void sharesSplit() {
        List<ExpenseSplit> splits = split("999.99", SplitType.SHARES, List.of(
                ExpenseSplitRequest.builder().userId(1L).shares(2).build(),
                ExpenseSplitRequest.builder().userId(2L).shares(1).build(),
                ExpenseSplitRequest.builder().userId(3L).shares(1).build()));

        assertEquals(new BigDecimal("500.00"), splits.get(0).getAmount());
        assertEquals(new BigDecimal("250.00"), splits.get(1).getAmount());
        assertEquals(new BigDecimal("249.99"), splits.get(2).getAmount());
        assertEquals(new BigDecimal("999.99"), sum(splits));
    }

    @Test
    @DisplayName("SHARES: rejects zero or missing shares")
    void sharesSplitInvalid() {
        assertThrows(BadRequestException.class, () -> split("100.00", SplitType.SHARES, List.of(
                ExpenseSplitRequest.builder().userId(1L).shares(0).build())));
        assertThrows(BadRequestException.class, () -> split("100.00", SplitType.SHARES, List.of(member(1))));
    }

    @Test
    @DisplayName("Rejects an empty participant list")
    void rejectsEmptySplits() {
        assertThrows(BadRequestException.class, () -> split("100.00", SplitType.EQUAL, List.of()));
    }

    @Test
    @DisplayName("Rejects a participant listed twice")
    void rejectsDuplicateParticipants() {
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> split("100.00", SplitType.EQUAL, List.of(member(1), member(2), member(1))));
        assertTrue(ex.getMessage().contains("more than once"));
    }

    @Test
    @DisplayName("Unknown participant surfaces as not found")
    void unknownParticipant() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> split("100.00", SplitType.EQUAL, List.of(member(99))));
    }
}
