package com.hemanth.banking.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-0123456789-abcdefghij";

    private final UserDetails ravi = new User("ravi@example.com", "x",
            List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));

    @Test
    void tokenContainsTheUserAndIsValid() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        String token = jwtService.generateToken(ravi);

        assertThat(jwtService.extractUsername(token)).isEqualTo("ravi@example.com");
        assertThat(jwtService.isTokenValid(token, ravi)).isTrue();
    }

    @Test
    void tokenIsInvalidForAnotherUser() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        String token = jwtService.generateToken(ravi);
        UserDetails priya = new User("priya@example.com", "x", List.of());

        assertThat(jwtService.isTokenValid(token, priya)).isFalse();
    }

    @Test
    void expiredTokenIsInvalid() {
        JwtService jwtService = new JwtService(SECRET, -1_000); // already expired
        String token = jwtService.generateToken(ravi);

        assertThat(jwtService.isTokenValid(token, ravi)).isFalse();
    }

    @Test
    void tokenSignedWithAnotherKeyIsInvalid() {
        String forged = new JwtService("a-completely-different-secret-key-9876543210", 60_000).generateToken(ravi);

        assertThat(new JwtService(SECRET, 60_000).isTokenValid(forged, ravi)).isFalse();
    }
}
