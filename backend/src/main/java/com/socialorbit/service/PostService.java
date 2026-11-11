package com.socialorbit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialorbit.dto.PostRequest;
import com.socialorbit.dto.PostResponse;
import com.socialorbit.dto.ZernioPublishResult;
import com.socialorbit.entity.Post;
import com.socialorbit.entity.PostStatus;
import com.socialorbit.entity.SocialAccount;
import com.socialorbit.entity.User;
import com.socialorbit.exception.BadRequestException;
import com.socialorbit.exception.ResourceNotFoundException;
import com.socialorbit.repository.PostRepository;
import com.socialorbit.repository.SocialAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PostService {

    private final PostRepository postRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final ZernioService zernioService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PostService(
            PostRepository postRepository,
            SocialAccountRepository socialAccountRepository,
            ZernioService zernioService) {
        this.postRepository = postRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.zernioService = zernioService;
    }

    public List<PostResponse> getPosts(User user, PostStatus status) {
        List<Post> posts;
        if (status != null) {
            posts = postRepository.findByUserIdAndStatusOrderByCreatedAtDesc(user.getId(), status);
        } else {
            posts = postRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        }
        return posts.stream()
            .map(PostResponse::fromEntity)
            .collect(Collectors.toList());
    }

    public PostResponse getPost(User user, Long id) {
        Post post = postRepository.findByIdAndUserId(id, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + id));
        return PostResponse.fromEntity(post);
    }

    @Transactional
    public PostResponse createPost(User user, PostRequest request) {
        String content = request.content() != null ? request.content().trim() : "";
        String mediaUrl = request.mediaUrl() != null && !request.mediaUrl().isBlank() ? request.mediaUrl().trim() : null;

        if (content.isEmpty() && mediaUrl == null) {
            throw new BadRequestException("Post must contain either text content or an image.");
        }

        Post post = new Post();
        post.setUser(user);
        post.setContent(content);
        post.setMediaUrl(mediaUrl);
        post.setTargetPlatforms(request.targetPlatforms() != null ? request.targetPlatforms().trim() : "");

        PostStatus targetStatus = PostStatus.DRAFT;
        boolean publishImmediately = false;

        if (request.status() != null && !request.status().isBlank()) {
            String s = request.status().trim().toUpperCase(Locale.ROOT);
            if ("PUBLISH_NOW".equals(s)) {
                publishImmediately = true;
                targetStatus = PostStatus.DRAFT;
            } else if ("SCHEDULED".equals(s)) {
                targetStatus = PostStatus.SCHEDULED;
                if (request.scheduledAt() == null) {
                    throw new BadRequestException("Scheduled date/time is required for scheduled posts.");
                }
                post.setScheduledAt(request.scheduledAt());
            } else {
                targetStatus = PostStatus.DRAFT;
            }
        }

        post.setStatus(targetStatus);
        Post saved = postRepository.save(post);

        if (publishImmediately) {
            return publishNow(user, saved.getId());
        }

        return PostResponse.fromEntity(saved);
    }

    @Transactional
    public PostResponse updatePost(User user, Long id, PostRequest request) {
        Post post = postRepository.findByIdAndUserId(id, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + id));

        String content = request.content() != null ? request.content().trim() : "";
        String mediaUrl = request.mediaUrl() != null && !request.mediaUrl().isBlank() ? request.mediaUrl().trim() : null;

        if (content.isEmpty() && mediaUrl == null) {
            throw new BadRequestException("Post must contain either text content or an image.");
        }

        post.setContent(content);
        post.setMediaUrl(mediaUrl);
        if (request.targetPlatforms() != null) {
            post.setTargetPlatforms(request.targetPlatforms().trim());
        }

        boolean publishImmediately = false;
        if (request.status() != null && !request.status().isBlank()) {
            String s = request.status().trim().toUpperCase(Locale.ROOT);
            if ("PUBLISH_NOW".equals(s)) {
                publishImmediately = true;
            } else if ("SCHEDULED".equals(s)) {
                post.setStatus(PostStatus.SCHEDULED);
                if (request.scheduledAt() != null) {
                    post.setScheduledAt(request.scheduledAt());
                }
            } else if ("DRAFT".equals(s)) {
                post.setStatus(PostStatus.DRAFT);
            }
        }

        if (post.getStatus() == PostStatus.SCHEDULED && request.scheduledAt() != null) {
            post.setScheduledAt(request.scheduledAt());
        }

        Post saved = postRepository.save(post);

        if (publishImmediately) {
            return publishNow(user, saved.getId());
        }

        return PostResponse.fromEntity(saved);
    }

    @Transactional
    public void deletePost(User user, Long id) {
        Post post = postRepository.findByIdAndUserId(id, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + id));
        postRepository.delete(post);
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public PostResponse publishNow(User user, Long id) {
        Post post = postRepository.findByIdAndUserId(id, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + id));

        // 1. Prevent duplicate publishing
        if (post.getStatus() == PostStatus.PUBLISHED) {
            throw new BadRequestException("This post has already been published.");
        }
        if (post.getStatus() == PostStatus.PROCESSING) {
            throw new BadRequestException("This post is currently processing. Please wait or sync status instead of republishing.");
        }

        // 2. Validate target platforms
        String targetPlatformsStr = post.getTargetPlatforms();
        if (targetPlatformsStr == null || targetPlatformsStr.isBlank()) {
            String err = "Please select at least one social channel to publish to.";
            post.setStatus(PostStatus.FAILED);
            post.setErrorMessage(err);
            postRepository.save(post);
            throw new BadRequestException(err);
        }

        List<String> requestedPlatforms = Arrays.stream(targetPlatformsStr.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(s -> s.toUpperCase(Locale.ROOT))
            .distinct()
            .toList();

        if (requestedPlatforms.isEmpty()) {
            String err = "Please select at least one social channel to publish to.";
            post.setStatus(PostStatus.FAILED);
            post.setErrorMessage(err);
            postRepository.save(post);
            throw new BadRequestException(err);
        }

        // 3. Prevent duplicate publishing of individual platforms on retries
        Set<String> alreadyAccepted = getAlreadyAcceptedPlatforms(post.getExternalPostIds());
        List<String> platformsToPublishNow = requestedPlatforms.stream()
            .filter(p -> !alreadyAccepted.contains(p))
            .toList();

        if (platformsToPublishNow.isEmpty()) {
            throw new BadRequestException("All target platforms have already been published or are processing.");
        }

        // 4. Resolve active connected accounts for remaining platforms
        List<SocialAccount> userAccounts = socialAccountRepository.findByUserId(user.getId());
        Map<String, SocialAccount> connectedByPlatform = userAccounts.stream()
            .filter(a -> "CONNECTED".equalsIgnoreCase(a.getStatus()))
            .filter(a -> a.getZernioAccountId() != null && !a.getZernioAccountId().isBlank())
            .collect(Collectors.toMap(
                a -> a.getPlatform().toUpperCase(Locale.ROOT),
                a -> a,
                (existing, replacement) -> existing
            ));

        List<String> missingPlatforms = new ArrayList<>();
        List<SocialAccount> accountsToPublish = new ArrayList<>();

        for (String platform : platformsToPublishNow) {
            SocialAccount account = connectedByPlatform.get(platform);
            if (account == null) {
                missingPlatforms.add(platform);
            } else {
                accountsToPublish.add(account);
            }
        }

        if (!missingPlatforms.isEmpty()) {
            String missingList = String.join(", ", missingPlatforms);
            String errorMsg = "Cannot publish: Missing active connected account for platform(s): " + missingList +
                ". Please connect your account(s) in Social Integrations first.";
            post.setStatus(PostStatus.FAILED);
            post.setErrorMessage(errorMsg);
            postRepository.save(post);
            throw new BadRequestException(errorMsg);
        }

        // 5. Validate platform-specific media requirements
        if (platformsToPublishNow.contains("INSTAGRAM")) {
            if (post.getMediaUrl() == null || post.getMediaUrl().isBlank()) {
                String err = "Instagram requires an image attachment. Text-only posts are not supported on Instagram.";
                post.setStatus(PostStatus.FAILED);
                post.setErrorMessage(err);
                postRepository.save(post);
                throw new BadRequestException(err);
            }
        }

        // 6. Dispatch publish request to Zernio
        try {
            ZernioPublishResult result = zernioService.publishPost(
                user,
                post.getContent(),
                post.getMediaUrl(),
                accountsToPublish
            );

            String mergedJson = mergeExternalPostIds(post.getExternalPostIds(), result.rawJson());
            updatePostStatusFromExternalIds(post, mergedJson, result.errorMessage());

            Post saved = postRepository.save(post);

            if (post.getStatus() == PostStatus.FAILED) {
                throw new BadRequestException(post.getErrorMessage());
            }

            return PostResponse.fromEntity(saved);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            post.setStatus(PostStatus.FAILED);
            String safeMsg = ex.getMessage() != null ? ex.getMessage() : "Publishing failed via Zernio.";
            post.setErrorMessage(safeMsg);
            postRepository.save(post);
            throw new BadRequestException(safeMsg);
        }
    }

    @Transactional
    public PostResponse syncPostStatus(User user, Long id) {
        Post post = postRepository.findByIdAndUserId(id, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + id));

        String zernioPostId = extractZernioPostId(post.getExternalPostIds());
        if (zernioPostId == null || zernioPostId.isBlank()) {
            return PostResponse.fromEntity(post);
        }

        ZernioPublishResult result = zernioService.getPostStatus(zernioPostId);
        String merged = mergeExternalPostIds(post.getExternalPostIds(), result.rawJson());
        updatePostStatusFromExternalIds(post, merged, result.errorMessage());
        Post saved = postRepository.save(post);
        return PostResponse.fromEntity(saved);
    }

    @SuppressWarnings("unchecked")
    private Set<String> getAlreadyAcceptedPlatforms(String externalPostIdsJson) {
        if (externalPostIdsJson == null || externalPostIdsJson.isBlank()) {
            return Collections.emptySet();
        }
        try {
            Map<String, Object> map = objectMapper.readValue(externalPostIdsJson, Map.class);
            if (map != null && map.get("platforms") instanceof Map<?, ?> platMap) {
                Set<String> accepted = new HashSet<>();
                platMap.forEach((k, v) -> {
                    if (v instanceof Map<?, ?> details) {
                        String status = details.get("status") != null ? String.valueOf(details.get("status")).toLowerCase(Locale.ROOT) : "";
                        if ("published".equals(status) || "success".equals(status)
                            || "processing".equals(status) || "in_progress".equals(status) || "queued".equals(status) || "pending".equals(status)) {
                            accepted.add(String.valueOf(k).toUpperCase(Locale.ROOT));
                        }
                    }
                });
                return accepted;
            }
        } catch (Exception ignored) {}
        return Collections.emptySet();
    }

    @SuppressWarnings("unchecked")
    private String extractZernioPostId(String externalPostIdsJson) {
        if (externalPostIdsJson == null || externalPostIdsJson.isBlank()) {
            return null;
        }
        try {
            Map<String, Object> map = objectMapper.readValue(externalPostIdsJson, Map.class);
            if (map != null && map.get("zernioPostId") != null) {
                return String.valueOf(map.get("zernioPostId")).trim();
            }
        } catch (Exception ignored) {}
        return null;
    }

    @SuppressWarnings("unchecked")
    private String mergeExternalPostIds(String existingJson, String newJson) {
        if (existingJson == null || existingJson.isBlank()) {
            return newJson;
        }
        if (newJson == null || newJson.isBlank()) {
            return existingJson;
        }
        try {
            Map<String, Object> existingMap = objectMapper.readValue(existingJson, LinkedHashMap.class);
            Map<String, Object> newMap = objectMapper.readValue(newJson, LinkedHashMap.class);

            if (newMap.get("zernioPostId") != null) {
                existingMap.put("zernioPostId", newMap.get("zernioPostId"));
            }
            if (newMap.get("status") != null) {
                existingMap.put("status", newMap.get("status"));
            }

            Map<String, Object> existingPlats = (Map<String, Object>) existingMap.computeIfAbsent("platforms", k -> new LinkedHashMap<String, Object>());
            if (newMap.get("platforms") instanceof Map<?, ?> newPlats) {
                newPlats.forEach((k, v) -> existingPlats.put(String.valueOf(k), v));
            }

            return objectMapper.writeValueAsString(existingMap);
        } catch (Exception e) {
            return newJson;
        }
    }

    @SuppressWarnings("unchecked")
    private void updatePostStatusFromExternalIds(Post post, String externalJson, String fallbackErrorMessage) {
        post.setExternalPostIds(externalJson);

        boolean hasAnyPublished = false;
        boolean hasAnyProcessing = false;
        boolean hasAnyFailed = false;
        boolean allPublished = false;
        List<String> failedDetails = new ArrayList<>();
        String topLevelStatus = null;

        if (externalJson != null && !externalJson.isBlank()) {
            try {
                Map<String, Object> map = objectMapper.readValue(externalJson, Map.class);
                if (map.get("status") != null) {
                    topLevelStatus = String.valueOf(map.get("status")).toLowerCase(Locale.ROOT);
                }

                if (map.get("platforms") instanceof Map<?, ?> platMap && !platMap.isEmpty()) {
                    for (Map.Entry<?, ?> entry : platMap.entrySet()) {
                        String plat = String.valueOf(entry.getKey()).toUpperCase(Locale.ROOT);
                        if (entry.getValue() instanceof Map<?, ?> details) {
                            String st = details.get("status") != null ? String.valueOf(details.get("status")).toLowerCase(Locale.ROOT) : "";
                            boolean isPub = "published".equals(st) || "success".equals(st);
                            boolean isProc = "processing".equals(st) || "in_progress".equals(st) || "queued".equals(st) || "pending".equals(st);

                            if (isProc) {
                                hasAnyProcessing = true;
                            } else if (isPub) {
                                hasAnyPublished = true;
                            } else {
                                hasAnyFailed = true;
                                String err = details.get("error") != null ? String.valueOf(details.get("error")) : "publishing rejected";
                                failedDetails.add(plat + ": " + err);
                            }
                        }
                    }
                    allPublished = !hasAnyFailed && !hasAnyProcessing && hasAnyPublished;
                } else if (topLevelStatus != null) {
                    if ("published".equals(topLevelStatus) || "success".equals(topLevelStatus)) {
                        allPublished = true;
                        hasAnyPublished = true;
                    } else if ("processing".equals(topLevelStatus) || "in_progress".equals(topLevelStatus) || "queued".equals(topLevelStatus) || "pending".equals(topLevelStatus)) {
                        hasAnyProcessing = true;
                    } else if ("partially_published".equals(topLevelStatus)) {
                        hasAnyFailed = true;
                        hasAnyPublished = true;
                    } else {
                        hasAnyFailed = true;
                    }
                }
            } catch (Exception ignored) {}
        }

        // Rule 1: If ANY selected platform is processing, the overall post must remain PROCESSING,
        // even if another platform has failed.
        if (hasAnyProcessing) {
            post.setStatus(PostStatus.PROCESSING);
            if (hasAnyFailed) {
                post.setErrorMessage("In progress with errors: " + String.join("; ", failedDetails));
            } else {
                post.setErrorMessage(null);
            }
        } else if (allPublished) {
            post.setStatus(PostStatus.PUBLISHED);
            if (post.getPublishedAt() == null) {
                post.setPublishedAt(Instant.now());
            }
            post.setErrorMessage(null);
        } else {
            post.setStatus(PostStatus.FAILED);
            String err;
            if (hasAnyPublished && !failedDetails.isEmpty()) {
                err = "Partially published: " + String.join("; ", failedDetails);
            } else if (!failedDetails.isEmpty()) {
                err = String.join("; ", failedDetails);
            } else if (hasAnyPublished && fallbackErrorMessage != null && !fallbackErrorMessage.startsWith("Partially published:")) {
                err = "Partially published: " + fallbackErrorMessage;
            } else {
                err = fallbackErrorMessage;
            }
            post.setErrorMessage(err != null ? err : "Publishing failed across selected platforms.");
        }
    }
}
