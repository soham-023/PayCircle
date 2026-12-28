package com.paycircle.service;

import com.paycircle.dto.GroupAnalyticsResponse;
import com.paycircle.entity.Expense;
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
}
