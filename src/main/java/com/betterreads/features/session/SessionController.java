package com.betterreads.features.session;

import com.betterreads.errors.RateLimitedResponse;
import com.betterreads.security.LoginCookies;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(LoginCookies.COOKIE_PATH)
@Tag(name = "Authentication", description = "Register and manage accounts.")
class SessionController {

    private final SessionService sessionService;

    SessionController(final SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user")
    @SecurityRequirements
    @ApiResponse(responseCode = "201", description = "Registration accepted")
    @ApiResponse(responseCode = "400", description = "Validation failed",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Username already taken",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @RateLimitedResponse
    public ResponseEntity<Void> register(@Valid @RequestBody final RegisterRequest request) {
        sessionService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
