package com.betterreads.features.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AccountControllerTest {

    private static final String EXPIRED =
        "; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Secure; HttpOnly; SameSite=Strict";

    private static final long USER_ID = 42L;

    private final AccountDeletionService deletion = mock(AccountDeletionService.class);

    private final PasswordChangeService change = mock(PasswordChangeService.class);

    private final AccountController controller = new AccountController(
        mock(PasswordResetService.class), mock(EmailVerificationService.class), deletion, change);

    @Test
    void shouldClearEveryLoginCookieOnDeletion() {
        final ResponseEntity<Void> response = controller.deleteMe(USER_ID);

        verify(deletion).deleteOwnAccount(USER_ID);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getHeaders().get(HttpHeaders.SET_COOKIE)).containsExactlyInAnyOrder(
            "__Host-access=; Path=/" + EXPIRED,
            "__Secure-refresh=; Path=/api/v1/auth" + EXPIRED);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldPassTheSessionToThePasswordChange() throws Exception {
        final UUID sessionId = UUID.randomUUID();
        final ChangePasswordRequest request = new ChangePasswordRequest("current", "replacement");
        final MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .build();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));

        final ResultActions result = mvc.perform(put("/api/v1/auth/me/password")
            .requestAttr("com.betterreads.security.sessionId", sessionId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"currentPassword":"current","newPassword":"replacement"}
                """));

        result.andExpect(status().isNoContent());
        verify(change).changePassword(USER_ID, request, sessionId);
    }
}
