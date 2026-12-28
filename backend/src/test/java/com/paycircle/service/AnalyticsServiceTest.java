package com.paycircle.service;

import com.paycircle.dto.GroupAnalyticsResponse;
import com.paycircle.dto.PersonalAnalyticsResponse;
import com.paycircle.entity.Expense;
import com.paycircle.entity.ExpenseSplit;
import com.paycircle.entity.Group;
import com.paycircle.entity.User;
import com.paycircle.enums.ExpenseCategory;
import com.paycircle.repository.ExpenseRepository;
import com.paycircle.repository.GroupRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private UserService userService;

    @Mock
    private GroupService groupService;

    @InjectMocks
    private AnalyticsService analyticsService;

    static User user(long id, String name) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        return u;
    }

    static Expense expense(String amount, User paidBy, LocalDate date) {
        return Expense.builder().amount(new BigDecimal(amount)).paidBy(paidBy)
                .category(ExpenseCategory.FOOD_AND_DRINK).expenseDate(date).build();
    }

    @Test
    @DisplayName("monthly trend is in calendar order across a year boundary, not alphabetical")
    void monthlyTrendIsChronological() {
        User asha = user(1L, "Asha");
        when(userService.getCurrentAuthenticatedUser()).thenReturn(asha);
        Group g = new Group();
        g.setId(5L);
        g.setName("Flat 4B");
        when(groupRepository.findById(5L)).thenReturn(Optional.of(g));
        when(expenseRepository.findByGroupIdOrderByExpenseDateDescCreatedAtDesc(5L)).thenReturn(List.of(
                expense("300.00", asha, LocalDate.of(2027, 4, 2)),
                expense("200.00", asha, LocalDate.of(2027, 1, 15)),
                expense("150.00", asha, LocalDate.of(2027, 1, 3)),
                expense("100.00", asha, LocalDate.of(2026, 12, 20))));

        GroupAnalyticsResponse r = analyticsService.getGroupAnalytics(5L);

        assertEquals(List.of("Dec 2026", "Jan 2027", "Apr 2027"), List.copyOf(r.getMonthlyTrend().keySet()));
        assertEquals(new BigDecimal("350.00"), r.getMonthlyTrend().get("Jan 2027"));
        assertEquals(new BigDecimal("750.00"), r.getTotalSpending());
    }

    private static void split(Expense e, User u, String amount) {
        e.getSplits().add(ExpenseSplit.builder().expense(e).user(u).amount(new BigDecimal(amount)).build());
    }

    @Test
    @DisplayName("personal analytics separates what you paid from your share and nets them")
    void personalPaidShareAndNet() {
        User asha = user(1L, "Asha");
        User ravi = user(2L, "Ravi");
        when(userService.getCurrentAuthenticatedUser()).thenReturn(asha);

        Expense dinner = expense("900.00", asha, LocalDate.of(2027, 1, 10));   // Asha paid, 3-way
        split(dinner, asha, "300.00");
        split(dinner, ravi, "600.00");
        Expense cab = expense("400.00", ravi, LocalDate.of(2027, 2, 1));       // Ravi paid, half each
        split(cab, asha, "200.00");
        split(cab, ravi, "200.00");
        when(expenseRepository.findAllUserExpenses(1L)).thenReturn(List.of(cab, dinner));

        PersonalAnalyticsResponse r = analyticsService.getPersonalAnalytics();

        assertEquals(new BigDecimal("900.00"), r.getTotalPaid());
        assertEquals(new BigDecimal("500.00"), r.getTotalShare());
        assertEquals(new BigDecimal("400.00"), r.getNetBalance());
        assertEquals(new BigDecimal("500.00"), r.getCategorySpending().get(ExpenseCategory.FOOD_AND_DRINK));
        assertEquals(List.of("Jan 2027", "Feb 2027"), List.copyOf(r.getMonthlyTrend().keySet()));
        assertEquals(new BigDecimal("200.00"), r.getMonthlyTrend().get("Feb 2027"));
    }

    @Test
    @DisplayName("no expenses gives zeroed totals and empty breakdowns")
    void personalEmpty() {
        when(userService.getCurrentAuthenticatedUser()).thenReturn(user(1L, "Asha"));
        when(expenseRepository.findAllUserExpenses(1L)).thenReturn(List.of());

        PersonalAnalyticsResponse r = analyticsService.getPersonalAnalytics();

        assertEquals(new BigDecimal("0.00"), r.getNetBalance());
        assertEquals(0, r.getMonthlyTrend().size());
        assertEquals(0, r.getCategorySpending().size());
    }
}
