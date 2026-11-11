package com.socialorbit.controller;

import com.socialorbit.dto.ConnectUrlResponse;
import com.socialorbit.dto.SocialAccountDto;
import com.socialorbit.entity.User;
import com.socialorbit.service.ZernioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/social")
public class SocialAccountController {

    private final ZernioService zernioService;
    private final String frontendUrl;

    public SocialAccountController(
            ZernioService zernioService,
            @Value("${app.frontend.url:http://localhost:5173}") String frontendUrl) {
        this.zernioService = zernioService;
        this.frontendUrl = (frontendUrl != null && !frontendUrl.isBlank()) ? frontendUrl.trim() : "http://localhost:5173";
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<SocialAccountDto>> getAccounts(@AuthenticationPrincipal User user) {
        List<SocialAccountDto> accounts = zernioService.getConnectedAccounts(user);
        return ResponseEntity.ok(accounts);
    }

    @GetMapping("/connect/{platform}")
    public ResponseEntity<ConnectUrlResponse> getConnectUrl(
            @AuthenticationPrincipal User user,
            @PathVariable String platform,
            @RequestParam(required = false) String redirectUrl) {
        ConnectUrlResponse response = zernioService.getConnectUrl(user, platform, redirectUrl);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/connect/{platform}")
    public ResponseEntity<ConnectUrlResponse> postConnectUrl(
            @AuthenticationPrincipal User user,
            @PathVariable String platform,
            @RequestParam(required = false) String redirectUrl) {
        ConnectUrlResponse response = zernioService.getConnectUrl(user, platform, redirectUrl);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/sync")
    public ResponseEntity<List<SocialAccountDto>> syncAccounts(@AuthenticationPrincipal User user) {
        List<SocialAccountDto> accounts = zernioService.syncAccounts(user);
        return ResponseEntity.ok(accounts);
    }

    @DeleteMapping("/accounts/{id}")
    public ResponseEntity<Void> disconnectAccount(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        zernioService.disconnectAccount(user, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> oauthCallback(
            @RequestParam(required = false) Boolean connected,
            @RequestParam(required = false) String error) {
        // Prevent open redirect: strictly use the fixed, configured frontendUrl
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(frontendUrl)
            .queryParam("tab", "accounts");

        if (error != null && !error.isBlank()) {
            builder.queryParam("error", "oauth_failed");
        } else {
            builder.queryParam("connected", String.valueOf(connected != null ? connected : true));
        }

        URI redirectUri = builder.build().encode().toUri();
        return ResponseEntity.status(HttpStatus.FOUND).location(redirectUri).build();
    }
}
