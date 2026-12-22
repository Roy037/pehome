package vn.hoidanit.jobhunter.controller;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jwt.Jwt;

import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.service.UserService;
import vn.hoidanit.jobhunter.util.SecurityUtil;

class RefreshTokenTests {
    SecurityUtil security = mock(SecurityUtil.class);
    UserService users = mock(UserService.class);
    AuthController controller = new AuthController(null, security, users, null, null, null, null, null, null, null);

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(7);
        user.setEmail("an@example.com");
        when(users.getUserByRefreshTokenAndEmail("current", "an@example.com")).thenReturn(user);
        when(users.handleGetUserByUsername("an@example.com")).thenReturn(user);
        when(security.createAccessToken(anyString(), any())).thenReturn("access");
        when(security.createRefreshToken(anyString(), any())).thenReturn("rotated");
        when(security.refreshCookie(anyString(), anyLong()))
                .thenAnswer(call -> ResponseCookie.from("refresh_token", call.<String>getArgument(0)).build());
    }

    void issued(Duration ago) {
        Instant at = Instant.now().minus(ago);
        when(security.checkValidRefreshToken("current")).thenReturn(Jwt.withTokenValue("current").header("alg", "HS512")
                .subject("an@example.com").issuedAt(at).expiresAt(at.plus(Duration.ofDays(100))).build());
    }

    @Test
    void twoRefreshesAtTheSameMomentBothSucceed() throws Exception {
        issued(Duration.ofSeconds(1));

        for (int call = 0; call < 2; call++) {
            String cookie = controller.getRefreshToken("current").getHeaders().getFirst(HttpHeaders.SET_COOKIE);
            assertTrue(cookie.startsWith("refresh_token=current"));
        }
        verify(users, never()).updateUserToken(anyString(), anyString());
    }

    @Test
    void aTokenOlderThanADayIsReplaced() throws Exception {
        issued(Duration.ofHours(25));

        String cookie = controller.getRefreshToken("current").getHeaders().getFirst(HttpHeaders.SET_COOKIE);

        assertTrue(cookie.startsWith("refresh_token=rotated"));
        verify(users).updateUserToken(eq("rotated"), eq("an@example.com"));
    }
}
