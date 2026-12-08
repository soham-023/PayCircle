package com.paycircle.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private static final String SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final String OTHER_SECRET = "5A7134743777217A25432A462D4A614E645267556B58703273357638792F423F";

    private JwtTokenProvider provider;

    private static JwtTokenProvider providerWith(String secret, long expirationMs) {
        JwtTokenProvider p = new JwtTokenProvider();
        ReflectionTestUtils.setField(p, "jwtSecret", secret);
        ReflectionTestUtils.setField(p, "jwtExpirationMs", expirationMs);
        return p;
    }

    @BeforeEach
    void setUp() {
        provider = providerWith(SECRET, 60_000);
    }

    @Test
    @DisplayName("Round-trips the user id through a signed token")
    void roundTrip() {
        String token = provider.generateTokenFromUserId(42L, "soham@paycircle.app");
        assertTrue(provider.validateToken(token));
        assertEquals(42L, provider.getUserIdFromJWT(token));
    }

    @Test
    @DisplayName("Rejects a token signed with a different key")
    void rejectsForeignSignature() {
        String foreign = providerWith(OTHER_SECRET, 60_000).generateTokenFromUserId(1L, "x@y.z");
        assertFalse(provider.validateToken(foreign));
    }

    @Test
    @DisplayName("Rejects an expired token")
    void rejectsExpired() {
        String expired = Jwts.builder()
                .subject("1")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)), Jwts.SIG.HS256)
                .compact();
        assertFalse(provider.validateToken(expired));
    }

    @Test
    @DisplayName("Rejects tampered, malformed and empty tokens")
    void rejectsGarbage() {
        String token = provider.generateTokenFromUserId(7L, "a@b.c");
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");
        assertFalse(provider.validateToken(tampered));
        assertFalse(provider.validateToken("not.a.jwt"));
        assertFalse(provider.validateToken(""));
    }
}
