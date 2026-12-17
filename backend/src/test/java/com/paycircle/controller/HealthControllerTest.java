package com.paycircle.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HealthControllerTest {

    @Test
    @DisplayName("Reports UP with a UTC ISO-8601 timestamp and uptime")
    void reportsStatus() {
        ResponseEntity<Map<String, Object>> response = new HealthController().healthCheck();
        Map<String, Object> body = response.getBody();

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(body);
        assertEquals("UP", body.get("status"));
        String timestamp = (String) body.get("timestamp");
        assertTrue(timestamp.endsWith("Z"), timestamp);
        assertDoesNotThrow(() -> Instant.parse(timestamp));
        assertTrue(((Number) body.get("uptimeSeconds")).longValue() >= 0);
    }
}
