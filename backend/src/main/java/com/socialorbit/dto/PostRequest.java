package com.socialorbit.dto;

import java.time.Instant;

public record PostRequest(
    String content,
    String mediaUrl,
    String targetPlatforms,
    String status,
    Instant scheduledAt
) {}
