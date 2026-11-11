package com.socialorbit.dto;

import java.util.Collections;
import java.util.Map;

public record ZernioPublishResult(
    String zernioPostId,
    String overallStatus,
    Map<String, PlatformResult> platformResults,
    String rawJson,
    String errorMessage
) {
    public record PlatformResult(
        String platform,
        String status,
        String platformPostId,
        String platformPostUrl,
        String error
    ) {
        public boolean isPublished() {
            return "published".equalsIgnoreCase(status) || "success".equalsIgnoreCase(status);
        }

        public boolean isProcessing() {
            return "processing".equalsIgnoreCase(status)
                || "in_progress".equalsIgnoreCase(status)
                || "queued".equalsIgnoreCase(status)
                || "pending".equalsIgnoreCase(status);
        }

        public boolean isAccepted() {
            return isPublished() || isProcessing();
        }

        public boolean isFailed() {
            return !isAccepted() || (error != null && !isProcessing());
        }

        public boolean isSuccess() {
            return isPublished();
        }
    }

    public ZernioPublishResult {
        if (platformResults == null) {
            platformResults = Collections.emptyMap();
        }
    }

    public boolean hasAnyProcessing() {
        if (!platformResults.isEmpty()) {
            return platformResults.values().stream().anyMatch(PlatformResult::isProcessing);
        }
        return "processing".equalsIgnoreCase(overallStatus)
            || "in_progress".equalsIgnoreCase(overallStatus)
            || "queued".equalsIgnoreCase(overallStatus);
    }

    public boolean isFullyPublished() {
        if (hasAnyProcessing()) {
            return false;
        }
        if (!platformResults.isEmpty()) {
            return platformResults.values().stream().allMatch(PlatformResult::isPublished);
        }
        return "published".equalsIgnoreCase(overallStatus) || "success".equalsIgnoreCase(overallStatus);
    }

    public boolean hasFailures() {
        if (!platformResults.isEmpty()) {
            return platformResults.values().stream().anyMatch(PlatformResult::isFailed);
        }
        return "failed".equalsIgnoreCase(overallStatus);
    }

    public boolean isFullySuccessful() {
        return isFullyPublished();
    }

    public boolean isPartiallySuccessful() {
        return hasFailures() && platformResults.values().stream().anyMatch(PlatformResult::isAccepted);
    }
}
