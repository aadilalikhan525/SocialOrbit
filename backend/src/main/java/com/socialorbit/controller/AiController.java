package com.socialorbit.controller;

import com.socialorbit.dto.AiGenerateRequest;
import com.socialorbit.dto.AiGenerateResponse;
import com.socialorbit.entity.User;
import com.socialorbit.service.GeminiService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final GeminiService geminiService;

    public AiController(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    @PostMapping("/generate")
    public ResponseEntity<AiGenerateResponse> generateCaption(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody AiGenerateRequest request) {
        AiGenerateResponse response = geminiService.generateCaption(request);
        return ResponseEntity.ok(response);
    }
}
