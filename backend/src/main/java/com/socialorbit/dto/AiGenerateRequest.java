package com.socialorbit.dto;

import jakarta.validation.constraints.NotBlank;

public record AiGenerateRequest(
    @NotBlank(message = "Prompt is required")
    String prompt,
    String tone,
    String platform
) {}
