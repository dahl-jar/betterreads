package com.betterreads.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Operations", description = "Service health")
@SecurityRequirements
public class PublicVersionController {

    private static final String VERSION_PATH = "/version";

    private final String versionText;

    public PublicVersionController(@Value("${APP_VERSION:unknown}") final String versionText) {
        this.versionText = versionText;
    }

    @GetMapping(path = VERSION_PATH, produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Running version")
    public ResponseEntity<String> version() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(this.versionText);
    }
}
