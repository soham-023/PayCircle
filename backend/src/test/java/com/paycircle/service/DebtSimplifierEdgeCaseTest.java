package com.paycircle.service;

import com.paycircle.dto.SuggestedSettlement;
import com.paycircle.dto.UserSummaryResponse;
import com.paycircle.util.DebtSimplifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DebtSimplifierEdgeCaseTest {

    private static Map<Long, UserSummaryResponse> users(long... ids) {
        Map<Long, UserSummaryResponse> map = new HashMap<>();
        for (long id : ids) {
            map.put(id, UserSummaryResponse.builder().id(id).name("User" + id).phone(String.valueOf(id)).build());
        }
        return map;
    }

    @Test
    @DisplayName("Returns no suggestions for null or empty input")
    void emptyInput() {
        assertTrue(DebtSimplifier.simplifyDebts(null, null).isEmpty());
        assertTrue(DebtSimplifier.simplifyDebts(users(1), Map.of()).isEmpty());
    }

    @Test
    @DisplayName("Skips users with no balance or no profile")
    void skipsUnknownUsersAndNullBalances() {
        Map<Long, BigDecimal> balances = new HashMap<>();
        balances.put(1L, new BigDecimal("-40"));
        balances.put(2L, new BigDecimal("40"));
        balances.put(3L, null);
        balances.put(99L, new BigDecimal("500"));

        List<SuggestedSettlement> result = DebtSimplifier.simplifyDebts(users(1, 2, 3), balances);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getFromUser().getId());
        assertEquals(2L, result.get(0).getToUser().getId());
        assertEquals(new BigDecimal("40.00"), result.get(0).getAmount());
    }

    @Test
    @DisplayName("Ignores balances under one paisa")
    void ignoresDust() {
        Map<Long, BigDecimal> balances = Map.of(1L, new BigDecimal("-0.004"), 2L, new BigDecimal("0.004"));
        assertTrue(DebtSimplifier.simplifyDebts(users(1, 2), balances).isEmpty());
    }

    @Test
    @DisplayName("Gives the same suggestions whatever order the balances arrive in")
    void deterministicOnTies() {
        Map<Long, BigDecimal> forward = new LinkedHashMap<>();
        forward.put(1L, new BigDecimal("30"));
        forward.put(2L, new BigDecimal("30"));
        forward.put(3L, new BigDecimal("-30"));
        forward.put(4L, new BigDecimal("-30"));

        Map<Long, BigDecimal> reverse = new LinkedHashMap<>();
        reverse.put(4L, new BigDecimal("-30"));
        reverse.put(3L, new BigDecimal("-30"));
        reverse.put(2L, new BigDecimal("30"));
        reverse.put(1L, new BigDecimal("30"));

        List<SuggestedSettlement> a = DebtSimplifier.simplifyDebts(users(1, 2, 3, 4), forward);
        List<SuggestedSettlement> b = DebtSimplifier.simplifyDebts(users(1, 2, 3, 4), reverse);

        assertEquals(2, a.size());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).getFromUser().getId(), b.get(i).getFromUser().getId());
            assertEquals(a.get(i).getToUser().getId(), b.get(i).getToUser().getId());
        }
        assertEquals(3L, a.get(0).getFromUser().getId());
        assertEquals(1L, a.get(0).getToUser().getId());
    }

    @Test
    @DisplayName("Settles every balance exactly, and nobody pays themselves")
    void settlesEverything() {
        Map<Long, BigDecimal> balances = new HashMap<>();
        balances.put(1L, new BigDecimal("120.50"));
        balances.put(2L, new BigDecimal("-33.17"));
        balances.put(3L, new BigDecimal("-57.33"));
        balances.put(4L, new BigDecimal("-30.00"));
        balances.put(5L, new BigDecimal("0.00"));

        List<SuggestedSettlement> result = DebtSimplifier.simplifyDebts(users(1, 2, 3, 4, 5), balances);

        Map<Long, BigDecimal> remaining = new HashMap<>(balances);
        for (SuggestedSettlement s : result) {
            assertNotEquals(s.getFromUser().getId(), s.getToUser().getId());
            assertTrue(s.getAmount().signum() > 0);
            remaining.merge(s.getFromUser().getId(), s.getAmount(), BigDecimal::add);
            remaining.merge(s.getToUser().getId(), s.getAmount().negate(), BigDecimal::add);
        }
        remaining.values().forEach(v -> assertEquals(0, v.signum(), "unsettled balance " + v));
        assertTrue(result.size() <= 3, "at most n-1 transfers for 4 non-zero balances");
    }
}
