package vn.hoidanit.jobhunter.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;

import vn.hoidanit.jobhunter.domain.request.ReqLoginDTO;
import vn.hoidanit.jobhunter.service.LoginThrottle;

class LoginMessageTests {
    @Test
    void aWrongPasswordIsExplainedInVietnamese() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        AuthenticationManagerBuilder builder = mock(AuthenticationManagerBuilder.class);
        LoginThrottle throttle = mock(LoginThrottle.class);
        when(builder.getObject()).thenReturn(manager);
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        AuthController controller = new AuthController(builder, null, null, null, null, null, null, throttle, null, null);
        ReqLoginDTO login = new ReqLoginDTO();
        login.setUsername("an@example.com");
        login.setPassword("wrong");

        Exception error = assertThrows(BadCredentialsException.class, () -> controller.login(login));

        assertEquals("Email hoặc mật khẩu không đúng.", error.getMessage());
        verify(throttle).failed("an@example.com");
    }
}
