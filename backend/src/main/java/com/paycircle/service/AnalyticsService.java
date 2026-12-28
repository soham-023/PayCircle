package com.paycircle.service;

import com.paycircle.dto.GroupAnalyticsResponse;
import com.paycircle.dto.PersonalAnalyticsResponse;
import com.paycircle.entity.Expense;
import com.paycircle.entity.ExpenseSplit;
import com.paycircle.entity.Group;
import com.paycircle.entity.User;
import com.paycircle.enums.ExpenseCategory;
import com.paycircle.exception.ResourceNotFoundException;
import com.paycircle.repository.ExpenseRepository;
import com.paycircle.repository.GroupRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    /** Labels such as "Jan 2027"; fixed to English so they do not change with the server locale. */
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final ExpenseRepository expenseRepository;
    private final GroupRepository groupRepository;
    private final UserService userService;
    private final GroupService groupService;

    @Transactional(readOnly = true)
    public GroupAnalyticsResponse getGroupAnalytics(Long groupId) {
        User currentUser = userService.getCurrentAuthenticatedUser();
        groupService.validateMembership(groupId, currentUser.getId());

        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found with id: " + groupId));

        List<Expense> expenses = expenseRepository.findByGroupIdOrderByExpenseDateDescCreatedAtDesc(groupId);

        BigDecimal total = BigDecimal.ZERO;
        Map<ExpenseCategory, BigDecimal> categoryMap = new LinkedHashMap<>();
        Map<String, BigDecimal> memberMap = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> monthlyMap = new TreeMap<>();

        for (Expense exp : expenses) {
            BigDecimal amt = exp.getAmount();
            total = total.add(amt);

            // Category spending
            categoryMap.put(exp.getCategory(),
                    categoryMap.getOrDefault(exp.getCategory(), BigDecimal.ZERO).add(amt));

            // Member spending (who paid)
            String memberName = exp.getPaidBy().getName();
            memberMap.put(memberName,
                    memberMap.getOrDefault(memberName, BigDecimal.ZERO).add(amt));

            // Monthly trend
            monthlyMap.merge(YearMonth.from(exp.getExpenseDate()), amt, BigDecimal::add);
        }

        return GroupAnalyticsResponse.builder()
                .groupId(group.getId())
                .groupName(group.getName())
                .totalSpending(total.setScale(2, RoundingMode.HALF_UP))
                .categorySpending(categoryMap)
                .memberSpending(memberMap)
                .monthlyTrend(toMonthLabels(monthlyMap))
                .build();
    }

    @Transactional(readOnly = true)
    public PersonalAnalyticsResponse getPersonalAnalytics() {
        User currentUser = userService.getCurrentAuthenticatedUser();
        Long currentUserId = currentUser.getId();

        List<Expense> userExpenses = expenseRepository.findAllUserExpenses(currentUserId);

        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalShare = BigDecimal.ZERO;
        Map<ExpenseCategory, BigDecimal> categoryMap = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> monthlyMap = new TreeMap<>();

        for (Expense exp : userExpenses) {
            if (exp.getPaidBy().getId().equals(currentUserId)) {
                totalPaid = totalPaid.add(exp.getAmount());
            }

            for (ExpenseSplit split : exp.getSplits()) {
                if (split.getUser().getId().equals(currentUserId)) {
                    totalShare = totalShare.add(split.getAmount());

                    categoryMap.put(exp.getCategory(),
                            categoryMap.getOrDefault(exp.getCategory(), BigDecimal.ZERO).add(split.getAmount()));

                    monthlyMap.merge(YearMonth.from(exp.getExpenseDate()), split.getAmount(), BigDecimal::add);
                }
            }
        }

        BigDecimal netBalance = totalPaid.subtract(totalShare);

        return PersonalAnalyticsResponse.builder()
                .totalPaid(totalPaid.setScale(2, RoundingMode.HALF_UP))
                .totalShare(totalShare.setScale(2, RoundingMode.HALF_UP))
                .netBalance(netBalance.setScale(2, RoundingMode.HALF_UP))
                .categorySpending(categoryMap)
                .monthlyTrend(toMonthLabels(monthlyMap))
                .build();
    }

    /**
     * Turns a chronologically sorted month map into display labels, keeping the order.
     * Sorting by the label text instead would put "Apr 2027" before "Jan 2027".
     */
    static Map<String, BigDecimal> toMonthLabels(Map<YearMonth, BigDecimal> byMonth) {
        Map<String, BigDecimal> labelled = new LinkedHashMap<>();
        byMonth.forEach((month, amount) -> labelled.put(month.format(MONTH_LABEL), amount));
        return labelled;
    }
}
