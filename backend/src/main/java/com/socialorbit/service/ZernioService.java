package com.socialorbit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialorbit.dto.ConnectUrlResponse;
import com.socialorbit.dto.SocialAccountDto;
import com.socialorbit.dto.ZernioPublishResult;
import com.socialorbit.entity.SocialAccount;
import com.socialorbit.entity.User;
import com.socialorbit.exception.BadRequestException;
import com.socialorbit.exception.ResourceNotFoundException;
import com.socialorbit.exception.ZernioException;
import com.socialorbit.repository.SocialAccountRepository;
import com.socialorbit.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ZernioService {

    private final UserRepository userRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RestClient restClient;
    private final String apiKey;
    private final String baseUrl;
    private final String publicUrl;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final Pattern SENSITIVE_PATTERN = Pattern.compile(
        "(?i)(bearer\\s+[a-z0-9_\\-\\.]+|sk_[a-z0-9_]+|api[_-]?key[:=]\\s*['\"]?[a-z0-9_\\-]+|token[:=]\\s*['\"]?[a-z0-9_\\-]+|https?://\\S+)"
    );

    private static final Map<String, String> PLATFORM_MAPPINGS = Map.of(
        "TWITTER", "twitter",
        "X", "twitter",
        "LINKEDIN", "linkedin",
        "FACEBOOK", "facebook",
        "INSTAGRAM", "instagram",
        "YOUTUBE", "youtube"
    );

    public ZernioService(
            UserRepository userRepository,
            SocialAccountRepository socialAccountRepository,
            @Value("${app.zernio.api-key:}") String apiKey,
            @Value("${app.zernio.base-url:https://zernio.com/api}") String baseUrl,
            @Value("${app.public-url:http://localhost:8080}") String publicUrl) {
        this.userRepository = userRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.baseUrl = normalizeBaseUrl(baseUrl);
        this.publicUrl = publicUrl != null ? publicUrl.trim() : "http://localhost:8080";

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        requestFactory.setReadTimeout(Duration.ofSeconds(15));

        this.restClient = RestClient.builder()
            .requestFactory(requestFactory)
            .build();
    }

    private static String normalizeBaseUrl(String url) {
        if (url == null || url.isBlank()) {
            return "https://zernio.com/api/v1";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (!trimmed.endsWith("/v1")) {
            trimmed = trimmed + "/v1";
        }
        return trimmed;
    }

    private void ensureApiKeyConfigured() {
        if (apiKey.isEmpty() || apiKey.equalsIgnoreCase("your_zernio_api_key")) {
            throw new ZernioException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "configuration_error",
                "Zernio API key is not configured in backend environment. Please set ZERNIO_API_KEY."
            );
        }
    }

    public String normalizePlatform(String platform) {
        if (platform == null || platform.isBlank()) {
            throw new BadRequestException("Platform is required");
        }
        String key = platform.trim().toUpperCase(Locale.ROOT);
        String mapped = PLATFORM_MAPPINGS.get(key);
        if (mapped == null) {
            throw new BadRequestException("Unsupported social platform: " + platform +
                ". Supported platforms: TWITTER, LINKEDIN, FACEBOOK, INSTAGRAM, YOUTUBE");
        }
        return mapped;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public String getOrCreateProfile(User user) {
        ensureApiKeyConfigured();
        if (user.getZernioProfileId() != null && !user.getZernioProfileId().isBlank()) {
            return user.getZernioProfileId();
        }

        String externalId = String.valueOf(user.getId());

        try {
            Map<String, Object> body = Map.of(
                "name", "SocialOrbit User " + user.getId(),
                "externalId", externalId
            );

            Map<String, Object> response = restClient.post()
                .uri(baseUrl + "/profiles")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);

            String profileId = null;
            if (response != null) {
                if (response.get("profile") instanceof Map<?, ?> profileMap) {
                    profileId = extractIdFromMap(profileMap);
                } else {
                    profileId = extractIdFromMap(response);
                }
            }

            if (profileId != null && !profileId.isBlank()) {
                user.setZernioProfileId(profileId);
                userRepository.save(user);
                return profileId;
            }
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "invalid_response", "Zernio did not return a valid profile ID");
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode() == HttpStatus.CONFLICT) {
                // Profile externalId already exists; query documented externalId filter
                String profileId = findProfileByExternalId(externalId);
                if (profileId != null) {
                    user.setZernioProfileId(profileId);
                    userRepository.save(user);
                    return profileId;
                }
            }
            handleZernioError(ex);
            throw ex;
        } catch (ZernioException ze) {
            throw ze;
        } catch (Exception ex) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "zernio_connection_error", "Unable to provision social profile via Zernio. Please try again later.");
        }
    }

    @SuppressWarnings("unchecked")
    private String findProfileByExternalId(String externalId) {
        if (externalId == null || externalId.isBlank()) {
            return null;
        }

        try {
            URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/profiles")
                .queryParam("externalId", externalId)
                .build()
                .toUri();

            Map<String, Object> response = restClient.get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .retrieve()
                .body(Map.class);

            if (response != null && response.get("profiles") instanceof List<?> profilesList) {
                for (Object item : profilesList) {
                    if (item instanceof Map<?, ?> pMap) {
                        Object ext = pMap.get("externalId");
                        if (ext != null && externalId.equals(String.valueOf(ext))) {
                            return extractIdFromMap(pMap);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // Failure to lookup results in null; caller handles profile creation safely
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private String executeConnectUrlRequest(String platformSlug, String profileId, String redirectUrl) {
        UriComponentsBuilder uriBuilder = UriComponentsBuilder.fromUriString(baseUrl)
            .path("/connect/{platform}")
            .queryParam("profileId", profileId);

        if (redirectUrl != null && !redirectUrl.isBlank()) {
            uriBuilder.queryParam("redirect_url", redirectUrl.trim());
        }

        URI connectUri = uriBuilder.buildAndExpand(platformSlug).encode().toUri();

        Map<String, Object> response = restClient.get()
            .uri(connectUri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
            .retrieve()
            .body(Map.class);

        String authUrl = null;
        if (response != null) {
            if (response.get("authUrl") instanceof String s) {
                authUrl = s;
            } else if (response.get("data") instanceof Map<?, ?> dataMap && dataMap.get("authUrl") instanceof String s) {
                authUrl = s;
            }
        }

        if (authUrl == null || authUrl.isBlank()) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "invalid_response", "Zernio did not return an authUrl for platform: " + platformSlug);
        }

        return authUrl;
    }

    @Transactional
    public ConnectUrlResponse getConnectUrl(User user, String platformInput, String redirectUrl) {
        ensureApiKeyConfigured();
        String platformSlug = normalizePlatform(platformInput);
        String profileId = getOrCreateProfile(user);

        try {
            String authUrl = executeConnectUrlRequest(platformSlug, profileId, redirectUrl);
            return new ConnectUrlResponse(authUrl);
        } catch (RestClientResponseException ex) {
            if (isProfileNotFound(ex) && user.getZernioProfileId() != null) {
                user.setZernioProfileId(null);
                userRepository.save(user);

                try {
                    String freshProfileId = getOrCreateProfile(user);
                    String authUrl = executeConnectUrlRequest(platformSlug, freshProfileId, redirectUrl);
                    return new ConnectUrlResponse(authUrl);
                } catch (RestClientResponseException retryEx) {
                    handleZernioError(retryEx);
                    throw retryEx;
                }
            }
            handleZernioError(ex);
            throw ex;
        } catch (ZernioException ze) {
            throw ze;
        } catch (Exception ex) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "zernio_connection_error", "Unable to generate OAuth authorization URL. Please try again later.");
        }
    }

    public List<SocialAccountDto> getConnectedAccounts(User user) {
        return socialAccountRepository.findByUserId(user.getId())
            .stream()
            .map(SocialAccountDto::fromEntity)
            .collect(Collectors.toList());
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public List<SocialAccountDto> syncAccounts(User user) {
        ensureApiKeyConfigured();
        String profileId = user.getZernioProfileId();
        if (profileId == null || profileId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            URI accountsUri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/accounts")
                .queryParam("profileId", profileId)
                .build()
                .toUri();

            Map<String, Object> response = restClient.get()
                .uri(accountsUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .retrieve()
                .body(Map.class);

            List<?> accountsList = null;
            if (response != null) {
                if (response.get("accounts") instanceof List<?> list) {
                    accountsList = list;
                } else if (response.get("data") instanceof List<?> list) {
                    accountsList = list;
                }
            }

            if (accountsList != null) {
                // Collect all Zernio account IDs returned for this active profile
                Set<String> activeProfileAccountIds = new HashSet<>();
                for (Object item : accountsList) {
                    if (item instanceof Map<?, ?> acc) {
                        String zId = extractIdFromMap(acc);
                        if (zId != null && !zId.isBlank()) {
                            activeProfileAccountIds.add(zId);
                        }
                    }
                }

                // Query current accounts stored in DB for this user
                List<SocialAccount> userAccounts = socialAccountRepository.findByUserId(user.getId());

                for (Object item : accountsList) {
                    if (!(item instanceof Map<?, ?> acc)) {
                        continue;
                    }

                    String zernioAccountId = extractIdFromMap(acc);
                    if (zernioAccountId == null || zernioAccountId.isBlank()) {
                        continue;
                    }

                    boolean isAccountActive = true;
                    if (acc.containsKey("isActive")) {
                        Object activeObj = acc.get("isActive");
                        isAccountActive = Boolean.TRUE.equals(activeObj) || "true".equalsIgnoreCase(String.valueOf(activeObj));
                    } else if (acc.containsKey("enabled")) {
                        Object enabledObj = acc.get("enabled");
                        isAccountActive = Boolean.TRUE.equals(enabledObj) || "true".equalsIgnoreCase(String.valueOf(enabledObj));
                    }

                    String rawPlatform = acc.get("platform") != null ? String.valueOf(acc.get("platform")) : "UNKNOWN";
                    String platformUpper = rawPlatform.toUpperCase(Locale.ROOT);
                    if (platformUpper.equals("TWITTER") || platformUpper.equals("X")) {
                        platformUpper = "TWITTER";
                    }
                    final String targetPlatform = platformUpper;

                    String username = acc.get("username") != null ? String.valueOf(acc.get("username")) :
                                     (acc.get("name") != null ? String.valueOf(acc.get("name")) : "Connected Account");
                    String profilePic = acc.get("profilePictureUrl") != null ? String.valueOf(acc.get("profilePictureUrl")) :
                                       (acc.get("avatarUrl") != null ? String.valueOf(acc.get("avatarUrl")) : null);

                    String resolvedPlatformUserId = acc.get("platformUserId") != null && !String.valueOf(acc.get("platformUserId")).isBlank()
                        ? String.valueOf(acc.get("platformUserId"))
                        : zernioAccountId;

                    // 1. Exact match by Zernio Account ID
                    Optional<SocialAccount> exactMatch = userAccounts.stream()
                        .filter(a -> zernioAccountId.equals(a.getZernioAccountId()))
                        .findFirst();

                    SocialAccount account;
                    if (exactMatch.isPresent()) {
                        account = exactMatch.get();
                        account.setAccountName(username);
                        account.setProfilePictureUrl(profilePic);
                        account.setStatus(isAccountActive ? "CONNECTED" : "DISCONNECTED");
                    } else {
                        // 2. Unambiguous stale record replacement:
                        // If this exact Zernio account ID is new, check if there is exactly one existing record
                        // for this user & platform whose stored zernioAccountId is absent from the active profile.
                        List<SocialAccount> platformCandidates = userAccounts.stream()
                            .filter(a -> targetPlatform.equalsIgnoreCase(a.getPlatform()))
                            .toList();

                        if (platformCandidates.size() == 1) {
                            SocialAccount candidate = platformCandidates.get(0);
                            boolean isCandidateAbsentFromProfile = candidate.getZernioAccountId() != null
                                && !activeProfileAccountIds.contains(candidate.getZernioAccountId());

                            if (isCandidateAbsentFromProfile) {
                                // Safe in-place update of the unambiguous stale record
                                account = candidate;
                                account.setZernioAccountId(zernioAccountId);
                                account.setPlatformUserId(resolvedPlatformUserId);
                                account.setAccountName(username);
                                account.setProfilePictureUrl(profilePic);
                                account.setStatus(isAccountActive ? "CONNECTED" : "DISCONNECTED");
                            } else if (isAccountActive) {
                                account = new SocialAccount();
                                account.setUser(user);
                                account.setPlatform(targetPlatform);
                                account.setPlatformUserId(resolvedPlatformUserId);
                                account.setZernioAccountId(zernioAccountId);
                                account.setAccountName(username);
                                account.setProfilePictureUrl(profilePic);
                                account.setStatus("CONNECTED");
                                userAccounts.add(account);
                            } else {
                                continue;
                            }
                        } else if (platformCandidates.isEmpty()) {
                            if (isAccountActive) {
                                account = new SocialAccount();
                                account.setUser(user);
                                account.setPlatform(targetPlatform);
                                account.setPlatformUserId(resolvedPlatformUserId);
                                account.setZernioAccountId(zernioAccountId);
                                account.setAccountName(username);
                                account.setProfilePictureUrl(profilePic);
                                account.setStatus("CONNECTED");
                                userAccounts.add(account);
                            } else {
                                continue;
                            }
                        } else {
                            // Multiple candidates exist for this platform; ambiguous to auto-replace.
                            continue;
                        }
                    }
                    socialAccountRepository.save(account);
                }
            }

            return socialAccountRepository.findByUserId(user.getId())
                .stream()
                .map(SocialAccountDto::fromEntity)
                .collect(Collectors.toList());
        } catch (RestClientResponseException ex) {
            if (isProfileNotFound(ex)) {
                // Invalidate stale profile ID so subsequent requests recover cleanly
                user.setZernioProfileId(null);
                userRepository.save(user);
                return Collections.emptyList();
            }
            handleZernioError(ex);
            throw ex;
        } catch (ZernioException ze) {
            throw ze;
        } catch (Exception ex) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "zernio_sync_error", "Unable to synchronize connected accounts from Zernio. Please try again later.");
        }
    }

    @Transactional
    public void disconnectAccount(User user, Long accountId) {
        ensureApiKeyConfigured();
        SocialAccount account = socialAccountRepository.findByIdAndUserId(accountId, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Social account not found with id: " + accountId));

        String zernioAccountId = account.getZernioAccountId();
        if (zernioAccountId != null && !zernioAccountId.isBlank()) {
            try {
                URI deleteUri = UriComponentsBuilder.fromUriString(baseUrl)
                    .path("/accounts/{accountId}")
                    .buildAndExpand(zernioAccountId)
                    .encode()
                    .toUri();

                restClient.delete()
                    .uri(deleteUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .retrieve()
                    .toBodilessEntity();
            } catch (RestClientResponseException ex) {
                // Delete local record only if Zernio confirmed 200 or confirmed the account is already absent (404)
                if (ex.getStatusCode() != HttpStatus.NOT_FOUND) {
                    handleZernioError(ex);
                    throw ex;
                }
            } catch (Exception ex) {
                if (ex instanceof ZernioException) {
                    throw (ZernioException) ex;
                }
                throw new ZernioException(HttpStatus.BAD_GATEWAY, "zernio_disconnect_error", "Unable to disconnect social account via Zernio. Please try again later.");
            }
        }

        socialAccountRepository.delete(account);
    }

    private String extractIdFromMap(Map<?, ?> map) {
        if (map == null) return null;
        if (map.get("_id") != null) return String.valueOf(map.get("_id"));
        if (map.get("id") != null) return String.valueOf(map.get("id"));
        return null;
    }

    @SuppressWarnings("unchecked")
    private boolean isProfileNotFound(RestClientResponseException ex) {
        if (ex.getStatusCode() != HttpStatus.NOT_FOUND) {
            return false;
        }
        try {
            Map<String, Object> errorBody = ex.getResponseBodyAs(Map.class);
            if (errorBody == null || errorBody.isEmpty()) {
                return false;
            }
            String param = errorBody.get("param") != null ? String.valueOf(errorBody.get("param")).toLowerCase(Locale.ROOT) : "";
            String code = errorBody.get("code") != null ? String.valueOf(errorBody.get("code")).toLowerCase(Locale.ROOT) : "";
            String error = errorBody.get("error") != null ? String.valueOf(errorBody.get("error")).toLowerCase(Locale.ROOT) : "";
            String message = errorBody.get("message") != null ? String.valueOf(errorBody.get("message")).toLowerCase(Locale.ROOT) : "";

            return param.contains("profile") ||
                   code.contains("profile") ||
                   error.contains("profile") ||
                   message.contains("profile") ||
                   message.contains("unknown or not accessible") ||
                   message.contains("inaccessible");
        } catch (Exception ignored) {
            return false;
        }
    }

    private String sanitizeErrorMessage(String raw, String defaultMessage) {
        if (raw == null || raw.isBlank()) {
            return defaultMessage;
        }
        String sanitized = SENSITIVE_PATTERN.matcher(raw).replaceAll("[REDACTED]").trim();
        if (sanitized.length() > 160) {
            sanitized = sanitized.substring(0, 160) + "...";
        }
        sanitized = sanitized.replaceAll("[^\\x20-\\x7E]", "");
        return sanitized.isEmpty() ? defaultMessage : sanitized;
    }

    @SuppressWarnings("unchecked")
    private void handleZernioError(RestClientResponseException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String errorType = "zernio_error";
        String extractedMessage = null;

        try {
            Map<String, Object> errorBody = ex.getResponseBodyAs(Map.class);
            if (errorBody != null) {
                if (errorBody.get("error") != null) {
                    extractedMessage = String.valueOf(errorBody.get("error"));
                } else if (errorBody.get("message") != null) {
                    extractedMessage = String.valueOf(errorBody.get("message"));
                }
                if (errorBody.get("type") != null) {
                    errorType = String.valueOf(errorBody.get("type"));
                } else if (errorBody.get("code") != null) {
                    errorType = String.valueOf(errorBody.get("code"));
                }
            }
        } catch (Exception ignored) {}

        String safeMessage = sanitizeErrorMessage(extractedMessage, "Zernio API request failed (" + status.value() + ")");

        if (status == HttpStatus.UNAUTHORIZED) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "authentication_error", "Invalid Zernio API key or authentication failure.");
        } else if (status == HttpStatus.FORBIDDEN || status == HttpStatus.PAYMENT_REQUIRED) {
            throw new ZernioException(HttpStatus.FORBIDDEN, "permission_error", "Zernio permission denied or billing limit reached: " + safeMessage);
        } else if (status == HttpStatus.TOO_MANY_REQUESTS) {
            throw new ZernioException(HttpStatus.TOO_MANY_REQUESTS, "rate_limit_error", "Zernio rate limit reached. Please try again later.");
        } else if (status == HttpStatus.NOT_FOUND) {
            throw new ZernioException(HttpStatus.NOT_FOUND, "not_found", "Requested resource was not found on Zernio.");
        }

        throw new ZernioException(status, errorType, safeMessage);
    }

    @SuppressWarnings("unchecked")
    public ZernioPublishResult publishPost(
            User user,
            String content,
            String mediaUrl,
            List<SocialAccount> accounts) {
        ensureApiKeyConfigured();
        if (accounts == null || accounts.isEmpty()) {
            throw new BadRequestException("At least one target social account must be provided for publishing.");
        }

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("content", content != null ? content : "");

        if (mediaUrl != null && !mediaUrl.isBlank()) {
            String resolvedUrl = mediaUrl.trim();
            if (resolvedUrl.startsWith("/") && publicUrl != null && !publicUrl.isBlank()) {
                resolvedUrl = publicUrl.replaceAll("/+$", "") + resolvedUrl;
            }
            Map<String, Object> mediaItem = new LinkedHashMap<>();
            mediaItem.put("type", "image");
            mediaItem.put("url", resolvedUrl);
            requestBody.put("mediaItems", List.of(mediaItem));
        }

        List<Map<String, Object>> platformList = new ArrayList<>();
        for (SocialAccount account : accounts) {
            String slug = normalizePlatform(account.getPlatform());
            Map<String, Object> platMap = new LinkedHashMap<>();
            platMap.put("platform", slug);
            platMap.put("accountId", account.getZernioAccountId());
            platformList.add(platMap);
        }
        requestBody.put("platforms", platformList);
        requestBody.put("publishNow", true);

        try {
            Map<String, Object> response = restClient.post()
                .uri(baseUrl + "/posts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(Map.class);

            return parsePublishResponse(response, accounts);
        } catch (RestClientResponseException ex) {
            handleZernioError(ex);
            throw ex;
        } catch (ZernioException ze) {
            throw ze;
        } catch (Exception ex) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "zernio_publish_error", "Unable to publish content via Zernio: " + sanitizeErrorMessage(ex.getMessage(), "Zernio communication failure"));
        }
    }

    @SuppressWarnings("unchecked")
    public ZernioPublishResult getPostStatus(String zernioPostId) {
        ensureApiKeyConfigured();
        if (zernioPostId == null || zernioPostId.isBlank()) {
            throw new BadRequestException("Zernio post ID is required to fetch post status.");
        }

        try {
            URI postUri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/posts/{id}")
                .buildAndExpand(zernioPostId.trim())
                .encode()
                .toUri();

            Map<String, Object> response = restClient.get()
                .uri(postUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .retrieve()
                .body(Map.class);

            return parsePublishResponse(response, Collections.emptyList());
        } catch (RestClientResponseException ex) {
            handleZernioError(ex);
            throw ex;
        } catch (ZernioException ze) {
            throw ze;
        } catch (Exception ex) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "zernio_status_error", "Unable to retrieve post status from Zernio: " + sanitizeErrorMessage(ex.getMessage(), "Zernio communication failure"));
        }
    }

    @SuppressWarnings("unchecked")
    private ZernioPublishResult parsePublishResponse(Map<String, Object> response, List<SocialAccount> requestedAccounts) {
        if (response == null || response.isEmpty()) {
            throw new ZernioException(HttpStatus.BAD_GATEWAY, "invalid_response", "Zernio returned an empty response on post publishing.");
        }

        Map<?, ?> postMap = response;
        if (response.get("post") instanceof Map<?, ?> m) {
            postMap = m;
        } else if (response.get("data") instanceof Map<?, ?> m) {
            postMap = m;
        }

        String zernioPostId = extractIdFromMap(postMap);
        if (zernioPostId == null && response != postMap) {
            zernioPostId = extractIdFromMap(response);
        }

        String topLevelStatus = postMap.get("status") != null ? String.valueOf(postMap.get("status")).toLowerCase(Locale.ROOT) : "published";

        Map<String, ZernioPublishResult.PlatformResult> platformResults = new LinkedHashMap<>();
        List<?> platformsList = null;
        if (postMap.get("platforms") instanceof List<?> list) {
            platformsList = list;
        } else if (response.get("platforms") instanceof List<?> list) {
            platformsList = list;
        }

        if (platformsList != null) {
            for (Object item : platformsList) {
                if (item instanceof Map<?, ?> pMap) {
                    String platName = pMap.get("platform") != null ? String.valueOf(pMap.get("platform")).toUpperCase(Locale.ROOT) : "UNKNOWN";
                    if ("TWITTER".equals(platName) || "X".equals(platName)) {
                        platName = "TWITTER";
                    }
                    String platStatus = pMap.get("status") != null ? String.valueOf(pMap.get("status")).toLowerCase(Locale.ROOT) : "published";
                    String platPostId = pMap.get("platformPostId") != null ? String.valueOf(pMap.get("platformPostId")) :
                                        (pMap.get("postId") != null ? String.valueOf(pMap.get("postId")) :
                                        (pMap.get("id") != null ? String.valueOf(pMap.get("id")) : null));
                    String platPostUrl = pMap.get("platformPostUrl") != null ? String.valueOf(pMap.get("platformPostUrl")) :
                                         (pMap.get("postUrl") != null ? String.valueOf(pMap.get("postUrl")) :
                                         (pMap.get("url") != null ? String.valueOf(pMap.get("url")) : null));
                    String platError = pMap.get("error") != null ? sanitizeErrorMessage(String.valueOf(pMap.get("error")), "Platform error") :
                                       (pMap.get("message") != null ? sanitizeErrorMessage(String.valueOf(pMap.get("message")), "Platform error") : null);

                    platformResults.put(platName, new ZernioPublishResult.PlatformResult(
                        platName,
                        platStatus,
                        platPostId,
                        platPostUrl,
                        platError
                    ));
                }
            }
        }

        // Fill in any requested accounts not returned explicitly in platforms array
        for (SocialAccount account : requestedAccounts) {
            String pUpper = account.getPlatform().toUpperCase(Locale.ROOT);
            if (!platformResults.containsKey(pUpper)) {
                platformResults.put(pUpper, new ZernioPublishResult.PlatformResult(
                    pUpper,
                    topLevelStatus,
                    zernioPostId,
                    null,
                    null
                ));
            }
        }

        long publishedCount = platformResults.values().stream().filter(ZernioPublishResult.PlatformResult::isPublished).count();
        long processingCount = platformResults.values().stream().filter(ZernioPublishResult.PlatformResult::isProcessing).count();
        long failedCount = platformResults.values().stream().filter(ZernioPublishResult.PlatformResult::isFailed).count();

        String calculatedStatus = topLevelStatus;
        if (processingCount > 0) {
            calculatedStatus = "processing";
        } else if (failedCount == 0 && publishedCount > 0) {
            calculatedStatus = "published";
        } else if (publishedCount > 0 && failedCount > 0) {
            calculatedStatus = "partially_published";
        } else if (publishedCount == 0 && failedCount > 0) {
            calculatedStatus = "failed";
        }

        String errorMessage = null;
        if (failedCount > 0) {
            List<String> failedDetails = new ArrayList<>();
            platformResults.forEach((plat, res) -> {
                if (res.isFailed()) {
                    String err = res.error() != null ? res.error() : "publishing rejected";
                    failedDetails.add(plat + ": " + err);
                }
            });
            errorMessage = String.join("; ", failedDetails);
        }

        // Generate clean JSON representation
        Map<String, Object> jsonMap = new LinkedHashMap<>();
        if (zernioPostId != null) {
            jsonMap.put("zernioPostId", zernioPostId);
        }
        jsonMap.put("status", calculatedStatus);
        Map<String, Object> platSummary = new LinkedHashMap<>();
        platformResults.forEach((k, v) -> {
            Map<String, Object> single = new LinkedHashMap<>();
            single.put("status", v.status());
            if (v.platformPostId() != null) single.put("platformPostId", v.platformPostId());
            if (v.platformPostUrl() != null) single.put("platformPostUrl", v.platformPostUrl());
            if (v.error() != null) single.put("error", v.error());
            platSummary.put(k, single);
        });
        jsonMap.put("platforms", platSummary);

        String rawJson = "";
        try {
            rawJson = objectMapper.writeValueAsString(jsonMap);
        } catch (Exception ignored) {}

        return new ZernioPublishResult(
            zernioPostId,
            calculatedStatus,
            platformResults,
            rawJson,
            errorMessage
        );
    }
}
