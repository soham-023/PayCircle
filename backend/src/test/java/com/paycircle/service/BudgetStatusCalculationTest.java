package com.paycircle.service;

import com.paycircle.dto.BudgetResponse;
import com.paycircle.entity.Budget;
import com.paycircle.entity.Expense;
import com.paycircle.entity.Group;
import com.paycircle.entity.User;
import com.paycircle.enums.ExpenseCategory;
import com.paycircle.repository.ExpenseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link BudgetService#calculateBudgetStatus}: how spend, remaining,
 * percentage and the warning/exceeded flags are derived for group and personal budgets.
 */
@ExtendWith(MockitoExtension.class)
class BudgetStatusCalculationTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @InjectMocks
    private BudgetService budgetService;

    private static Expense expense(String amount, ExpenseCategory category, LocalDate date) {
        return Expense.builder().amount(new BigDecimal(amount)).category(category).expenseDate(date).build();
    }

    private static Group group() {
        Group g = new Group();
        g.setId(5L);
        g.setName("Goa Trip");
        return g;
    }

    private static Budget groupBudget(String limit, ExpenseCategory category) {
        return Budget.builder().id(1L).group(group()).category(category)
                .limitAmount(new BigDecimal(limit)).month(2).year(2027).alertThresholdPercent(80).build();
    }

    private void groupSpends(Expense... expenses) {
        when(expenseRepository.findByGroupIdAndDateBetween(5L, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28)))
                .thenReturn(List.of(expenses));
    }

    @Test
    @DisplayName("group budget sums the month's expenses and reports what is left")
    void groupBudgetUnderLimit() {
        groupSpends(expense("1200.00", ExpenseCategory.FOOD_AND_DRINK, LocalDate.of(2027, 2, 3)),
                expense("800.00", ExpenseCategory.TRANSPORTATION, LocalDate.of(2027, 2, 9)));

        BudgetResponse r = budgetService.calculateBudgetStatus(groupBudget("5000.00", null));

        assertEquals(new BigDecimal("2000.00"), r.getSpentAmount());
        assertEquals(new BigDecimal("3000.00"), r.getRemainingAmount());
        assertEquals(40.0, r.getPercentageUsed());
        assertFalse(r.getIsWarning());
        assertFalse(r.getIsExceeded());
        assertEquals("Goa Trip", r.getGroupName());
    }

    @Test
    @DisplayName("a category budget only counts expenses in that category")
    void categoryFilter() {
        groupSpends(expense("900.00", ExpenseCategory.FOOD_AND_DRINK, LocalDate.of(2027, 2, 3)),
                expense("5000.00", ExpenseCategory.TRANSPORTATION, LocalDate.of(2027, 2, 9)));

        BudgetResponse r = budgetService.calculateBudgetStatus(groupBudget("1000.00", ExpenseCategory.FOOD_AND_DRINK));

        assertEquals(new BigDecimal("900.00"), r.getSpentAmount());
        assertEquals(90.0, r.getPercentageUsed());
        assertTrue(r.getIsWarning());
        assertFalse(r.getIsExceeded());
    }

    @Test
    @DisplayName("spend above the limit is exceeded with a negative remainder")
    void exceeded() {
        groupSpends(expense("1250.50", ExpenseCategory.FOOD_AND_DRINK, LocalDate.of(2027, 2, 3)));

        BudgetResponse r = budgetService.calculateBudgetStatus(groupBudget("1000.00", null));

        assertTrue(r.getIsExceeded());
        assertEquals(new BigDecimal("-250.50"), r.getRemainingAmount());
        assertEquals(125.05, r.getPercentageUsed());
    }

    @Test
    @DisplayName("personal budget ignores expenses outside the budget month")
    void personalBudgetMonthBoundaries() {
        User me = new User();
        me.setId(1L);
        Budget budget = Budget.builder().id(2L).user(me).limitAmount(new BigDecimal("1000.00"))
                .month(2).year(2027).alertThresholdPercent(80).build();
        when(expenseRepository.findAllUserExpenses(1L)).thenReturn(List.of(
                expense("100.00", ExpenseCategory.FOOD_AND_DRINK, LocalDate.of(2027, 1, 31)),
                expense("200.00", ExpenseCategory.FOOD_AND_DRINK, LocalDate.of(2027, 2, 1)),
                expense("300.00", ExpenseCategory.FOOD_AND_DRINK, LocalDate.of(2027, 2, 28)),
                expense("400.00", ExpenseCategory.FOOD_AND_DRINK, LocalDate.of(2027, 3, 1))));

        BudgetResponse r = budgetService.calculateBudgetStatus(budget);

        assertEquals(new BigDecimal("500.00"), r.getSpentAmount());
        assertNull(r.getGroupId());
    }
}
