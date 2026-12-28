package com.paycircle.service;

import com.paycircle.dto.CreateExpenseRequest;
import com.paycircle.entity.Group;
import com.paycircle.entity.GroupMember;
import com.paycircle.entity.RecurringExpense;
import com.paycircle.entity.User;
import com.paycircle.enums.ExpenseCategory;
import com.paycircle.enums.RecurringFrequency;
import com.paycircle.exception.ResourceNotFoundException;
import com.paycircle.exception.UnauthorizedException;
import com.paycircle.repository.GroupMemberRepository;
import com.paycircle.repository.RecurringExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecurringExpenseServiceTest {

    @Mock
    private RecurringExpenseRepository recurringExpenseRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private UserService userService;

    @Mock
    private GroupService groupService;

    @Mock
    private ExpenseService expenseService;

    @InjectMocks
    private RecurringExpenseService recurringExpenseService;

    private RecurringExpense recurring;

    @BeforeEach
    void setUp() {
        User me = new User();
        me.setId(1L);
        me.setName("Asha");
        when(userService.getCurrentAuthenticatedUser()).thenReturn(me);

        Group group = new Group();
        group.setId(5L);
        group.setName("Flat 4B");

        recurring = RecurringExpense.builder()
                .id(20L).group(group).paidBy(me).title("Rent")
                .amount(new BigDecimal("30000.00")).category(ExpenseCategory.HOUSING_AND_RENT)
                .frequency(RecurringFrequency.MONTHLY).nextDueDate(LocalDate.of(2027, 1, 31))
                .isActive(true).build();
        when(recurringExpenseRepository.findById(20L)).thenReturn(Optional.of(recurring));
        when(recurringExpenseRepository.save(any(RecurringExpense.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("a group member can pause a recurring expense")
    void memberCanToggle() {
        assertFalse(recurringExpenseService.toggleStatus(20L).getIsActive());
        verify(groupService).validateMembership(5L, 1L);
    }

    @Test
    @DisplayName("a non-member cannot pause someone else's recurring expense")
    void nonMemberCannotToggle() {
        doThrow(new UnauthorizedException("Access denied")).when(groupService).validateMembership(5L, 1L);

        assertThrows(UnauthorizedException.class, () -> recurringExpenseService.toggleStatus(20L));
        assertTrue(recurring.getIsActive());
        verify(recurringExpenseRepository, never()).save(any());
    }

    @Test
    @DisplayName("a non-member cannot trigger a recurring expense into a group")
    void nonMemberCannotTrigger() {
        doThrow(new UnauthorizedException("Access denied")).when(groupService).validateMembership(5L, 1L);

        assertThrows(UnauthorizedException.class, () -> recurringExpenseService.triggerDueRecurringExpense(20L));
        verifyNoInteractions(expenseService);
    }

    @Test
    @DisplayName("unknown recurring id is not found")
    void unknownId() {
        when(recurringExpenseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> recurringExpenseService.toggleStatus(99L));
    }

    private static GroupMember member(long userId) {
        User u = new User();
        u.setId(userId);
        return GroupMember.builder().user(u).build();
    }

    @Test
    @DisplayName("triggering posts an equal split across every member and advances the due date")
    void triggerCreatesExpenseAndAdvances() {
        when(groupMemberRepository.findByGroupId(5L)).thenReturn(List.of(member(1L), member(2L), member(3L)));

        recurringExpenseService.triggerDueRecurringExpense(20L);

        ArgumentCaptor<CreateExpenseRequest> created = ArgumentCaptor.forClass(CreateExpenseRequest.class);
        verify(expenseService).createExpense(created.capture());
        CreateExpenseRequest req = created.getValue();
        assertEquals("[Recurring] Rent", req.getTitle());
        assertEquals(5L, req.getGroupId());
        assertEquals(1L, req.getPaidById());
        assertEquals(3, req.getSplits().size());
        // 31 Jan + 1 month clamps to the last day of February
        assertEquals(LocalDate.of(2027, 2, 28), recurring.getNextDueDate());
    }

    @Test
    @DisplayName("daily, weekly and yearly templates advance by their own period")
    void otherFrequenciesAdvance() {
        when(groupMemberRepository.findByGroupId(5L)).thenReturn(List.of(member(1L)));

        recurring.setFrequency(RecurringFrequency.DAILY);
        recurringExpenseService.triggerDueRecurringExpense(20L);
        assertEquals(LocalDate.of(2027, 2, 1), recurring.getNextDueDate());

        recurring.setFrequency(RecurringFrequency.WEEKLY);
        recurringExpenseService.triggerDueRecurringExpense(20L);
        assertEquals(LocalDate.of(2027, 2, 8), recurring.getNextDueDate());

        recurring.setFrequency(RecurringFrequency.YEARLY);
        recurringExpenseService.triggerDueRecurringExpense(20L);
        assertEquals(LocalDate.of(2028, 2, 8), recurring.getNextDueDate());
    }
}
