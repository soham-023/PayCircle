package com.paycircle.service;

import com.paycircle.dto.SuggestedSettlement;
import com.paycircle.dto.UserSummaryResponse;
import com.paycircle.util.DebtSimplifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class DebtSimplifierTest {

    @Test
    @DisplayName("Should simplify 3-way circular debt into minimal transactions")
    public void testSimplifyCircularDebts() {
        // User 1 owes User 2 $50, User 2 owes User 3 $50
        // Net balances:
        // User 1: -50 (Debtor)
        // User 2: 0 (Settled)
        // User 3: +50 (Creditor)
        // Algorithm should simplify to: User 1 pays User 3 $50 directly (1 transaction instead of 2!)

        Map<Long, UserSummaryResponse> users = new HashMap<>();
        users.put(1L, UserSummaryResponse.builder().id(1L).name("Alice").phone("+911111111111").upiId("alice@upi").build());
        users.put(2L, UserSummaryResponse.builder().id(2L).name("Bob").phone("+912222222222").upiId("bob@upi").build());
        users.put(3L, UserSummaryResponse.builder().id(3L).name("Charlie").phone("+913333333333").upiId("charlie@upi").build());

        Map<Long, BigDecimal> netBalances = new HashMap<>();
        netBalances.put(1L, new BigDecimal("-50.00"));
        netBalances.put(2L, new BigDecimal("0.00"));
        netBalances.put(3L, new BigDecimal("50.00"));

        List<SuggestedSettlement> suggestions = DebtSimplifier.simplifyDebts(users, netBalances);

        assertEquals(1, suggestions.size(), "Should produce exactly 1 simplified transaction");
        assertEquals(1L, suggestions.get(0).getFromUser().getId(), "Alice should be debtor");
        assertEquals(3L, suggestions.get(0).getToUser().getId(), "Charlie should be creditor");
        assertEquals(new BigDecimal("50.00"), suggestions.get(0).getAmount());
        assertNotNull(suggestions.get(0).getUpiDeepLink(), "Should generate UPI deep link for creditor");
    }

    @Test
    @DisplayName("Should handle 4 users with mixed positive and negative balances")
    public void testMultipleDebtorsAndCreditors() {
        Map<Long, UserSummaryResponse> users = new HashMap<>();
        users.put(1L, UserSummaryResponse.builder().id(1L).name("User1").phone("1").build());
        users.put(2L, UserSummaryResponse.builder().id(2L).name("User2").phone("2").build());
        users.put(3L, UserSummaryResponse.builder().id(3L).name("User3").phone("3").build());
        users.put(4L, UserSummaryResponse.builder().id(4L).name("User4").phone("4").build());

        // Net balances sum to zero:
        // 1: +100
        // 2: +50
        // 3: -80
        // 4: -70
        Map<Long, BigDecimal> netBalances = new HashMap<>();
        netBalances.put(1L, new BigDecimal("100.00"));
        netBalances.put(2L, new BigDecimal("50.00"));
        netBalances.put(3L, new BigDecimal("-80.00"));
        netBalances.put(4L, new BigDecimal("-70.00"));

        List<SuggestedSettlement> suggestions = DebtSimplifier.simplifyDebts(users, netBalances);

        // Max transactions for 4 users is at most 3
        assertTrue(suggestions.size() <= 3);

        BigDecimal totalSettled = suggestions.stream()
                .map(SuggestedSettlement::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(new BigDecimal("150.00"), totalSettled, "Total settled amount should match total positive credit");
    }

    private static UserSummaryResponse user(long id, String upi) {
        return UserSummaryResponse.builder().id(id).name("User" + id).phone(String.valueOf(id)).upiId(upi).build();
    }

    @Test
    @DisplayName("Returns no suggestions when everyone is settled")
    public void testAllSettled() {
        Map<Long, UserSummaryResponse> users = Map.of(1L, user(1, null), 2L, user(2, null));
        Map<Long, BigDecimal> balances = Map.of(1L, BigDecimal.ZERO, 2L, new BigDecimal("0.004"));

        assertTrue(DebtSimplifier.simplifyDebts(users, balances).isEmpty());
        assertTrue(DebtSimplifier.simplifyDebts(Map.of(), Map.of()).isEmpty());
    }

    @Test
    @DisplayName("Skips balances for users missing from the member map")
    public void testUnknownUserIgnored() {
        Map<Long, UserSummaryResponse> users = Map.of(1L, user(1, "u1@upi"), 2L, user(2, "u2@upi"));
        Map<Long, BigDecimal> balances = new HashMap<>();
        balances.put(1L, new BigDecimal("40.00"));
        balances.put(2L, new BigDecimal("-40.00"));
        balances.put(99L, new BigDecimal("-500.00"));

        List<SuggestedSettlement> suggestions = DebtSimplifier.simplifyDebts(users, balances);

        assertEquals(1, suggestions.size());
        assertEquals(2L, suggestions.get(0).getFromUser().getId());
        assertEquals(new BigDecimal("40.00"), suggestions.get(0).getAmount());
    }

    @Test
    @DisplayName("One creditor, many debtors: N-1 transfers that clear every debt")
    public void testSingleCreditorManyDebtors() {
        Map<Long, UserSummaryResponse> users = new HashMap<>();
        Map<Long, BigDecimal> balances = new HashMap<>();
        users.put(1L, user(1, "host@okaxis"));
        balances.put(1L, new BigDecimal("300.00"));
        for (long id = 2; id <= 5; id++) {
            users.put(id, user(id, null));
            balances.put(id, new BigDecimal("-75.00"));
        }

        List<SuggestedSettlement> suggestions = DebtSimplifier.simplifyDebts(users, balances);

        assertEquals(4, suggestions.size());
        suggestions.forEach(s -> {
            assertEquals(1L, s.getToUser().getId());
            assertEquals(new BigDecimal("75.00"), s.getAmount());
            assertTrue(s.getUpiDeepLink().startsWith("upi://pay?pa=host@okaxis"));
        });
    }

    @Test
    @DisplayName("No UPI link when the creditor has no UPI id")
    public void testNoUpiLinkWithoutCreditorVpa() {
        Map<Long, UserSummaryResponse> users = Map.of(1L, user(1, null), 2L, user(2, "debtor@upi"));
        Map<Long, BigDecimal> balances = Map.of(1L, new BigDecimal("10.00"), 2L, new BigDecimal("-10.00"));

        List<SuggestedSettlement> suggestions = DebtSimplifier.simplifyDebts(users, balances);

        assertEquals(1, suggestions.size());
        assertNull(suggestions.get(0).getUpiDeepLink());
    }

    @Test
    @DisplayName("Applying the suggestions brings every balance back to zero")
    public void testSuggestionsClearAllBalances() {
        Map<Long, UserSummaryResponse> users = new HashMap<>();
        Map<Long, BigDecimal> balances = new HashMap<>();
        String[] values = {"123.45", "-67.89", "-55.56", "210.00", "-150.00", "-60.00"};
        for (int i = 0; i < values.length; i++) {
            long id = i + 1;
            users.put(id, user(id, null));
            balances.put(id, new BigDecimal(values[i]));
        }

        List<SuggestedSettlement> suggestions = DebtSimplifier.simplifyDebts(users, balances);
        assertTrue(suggestions.size() <= values.length - 1, "At most N-1 transfers");

        Map<Long, BigDecimal> after = new HashMap<>(balances);
        for (SuggestedSettlement s : suggestions) {
            after.merge(s.getFromUser().getId(), s.getAmount(), BigDecimal::add);
            after.merge(s.getToUser().getId(), s.getAmount().negate(), BigDecimal::add);
        }
        after.values().forEach(b -> assertEquals(0, b.signum(), "Balance left over: " + b));
    }
}
