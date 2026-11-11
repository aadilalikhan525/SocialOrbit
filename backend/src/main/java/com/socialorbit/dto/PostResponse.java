package com.socialorbit.dto;

import com.socialorbit.entity.Post;
import com.socialorbit.entity.PostStatus;

import java.time.Instant;

public record PostResponse(
    Long id,
    Long userId,
    String content,
    String mediaUrl,
    String targetPlatforms,
    PostStatus status,
    Instant scheduledAt,
    Instant publishedAt,
    String externalPostIds,
    String errorMessage,
    Instant createdAt,
    Instant updatedAt
) {
    public static PostResponse fromEntity(Post post) {
        return new PostResponse(
            post.getId(),
            post.getUser() != null ? post.getUser().getId() : null,
            post.getContent(),
            post.getMediaUrl(),
            post.getTargetPlatforms() != null ? post.getTargetPlatforms() : "",
            post.getStatus(),
            post.getScheduledAt(),
            post.getPublishedAt(),
            post.getExternalPostIds(),
            post.getErrorMessage(),
            post.getCreatedAt(),
            post.getUpdatedAt()
        );
    }
}
