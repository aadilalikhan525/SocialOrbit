package com.socialorbit.service;

import com.socialorbit.dto.AiGenerateRequest;
import com.socialorbit.dto.AiGenerateResponse;
import com.socialorbit.exception.BadRequestException;
import com.socialorbit.exception.GeminiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class GeminiService {

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final RestClient restClient;

    private static final Pattern SENSITIVE_PATTERN = Pattern.compile(
        "(?i)(bearer\\s+[a-z0-9_\\-\\.]+|sk_[a-z0-9_]+|api[_-]?key[:=]\\s*['\"]?[a-z0-9_\\-]+|token[:=]\\s*['\"]?[a-z0-9_\\-]+|AIza[0-9A-Za-z\\-_]{35}|https?://\\S+)"
    );

    @Autowired
    public GeminiService(
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-3.5-flash-lite}") String model,
            @Value("${app.gemini.base-url:https://generativelanguage.googleapis.com}") String baseUrl) {
        this(apiKey, model, baseUrl, createDefaultRestClient());
    }

    public GeminiService(String apiKey, String model, String baseUrl, RestClient restClient) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = (model != null && !model.isBlank()) ? model.trim() : "gemini-3.5-flash-lite";
        this.baseUrl = normalizeBaseUrl(baseUrl);
        this.restClient = restClient != null ? restClient : createDefaultRestClient();
    }

    public String getModel() {
        return this.model;
    }

    private static RestClient createDefaultRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        requestFactory.setReadTimeout(Duration.ofSeconds(25));
        return RestClient.builder()
            .requestFactory(requestFactory)
            .build();
    }

    private static String normalizeBaseUrl(String url) {
        if (url == null || url.isBlank()) {
            return "https://generativelanguage.googleapis.com";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private void ensureApiKeyConfigured() {
        if (apiKey.isEmpty() || apiKey.equalsIgnoreCase("your_gemini_api_key")) {
            throw new GeminiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "configuration_error",
                "Gemini API key is not configured in backend environment. Please set GEMINI_API_KEY."
            );
        }
    }

    public AiGenerateResponse generateCaption(AiGenerateRequest request) {
        if (request == null || request.prompt() == null || request.prompt().isBlank()) {
            throw new BadRequestException("Prompt is required");
        }
        ensureApiKeyConfigured();

        try {
            String caption = callGeminiGenerate(this.model, request);
            return new AiGenerateResponse(caption);
        } catch (RestClientResponseException ex) {
            handleGeminiError(ex);
            throw ex;
        } catch (ResourceAccessException ex) {
            throw new GeminiException(HttpStatus.GATEWAY_TIMEOUT, "timeout_error", "Connection to Gemini AI service timed out. Please try again.");
        } catch (GeminiException ge) {
            throw ge;
        } catch (Exception ex) {
            throw new GeminiException(HttpStatus.BAD_GATEWAY, "gemini_error", "Failed to communicate with Gemini AI service: " + sanitizeErrorMessage(ex.getMessage(), "Unknown error"));
        }
    }

    @SuppressWarnings("unchecked")
    private String callGeminiGenerate(String modelName, AiGenerateRequest request) {
        String promptText = buildPrompt(request.prompt(), request.tone(), request.platform());
        String url = String.format("%s/v1beta/models/%s:generateContent", baseUrl, modelName);

        Map<String, Object> requestBody = Map.of(
            "contents", List.of(
                Map.of(
                    "role", "user",
                    "parts", List.of(
                        Map.of("text", promptText)
                    )
                )
            ),
            "generationConfig", Map.of(
                "temperature", 0.7,
                "maxOutputTokens", 800
            )
        );

        Map<String, Object> response = restClient.post()
            .uri(url)
            .header("x-goog-api-key", apiKey)
            .contentType(MediaType.APPLICATION_JSON)
            .body(requestBody)
            .retrieve()
            .body(Map.class);

        return extractCaptionFromResponse(response);
    }

    private String extractCaptionFromResponse(Map<String, Object> response) {
        if (response != null && response.get("candidates") instanceof List<?> candidates && !candidates.isEmpty()) {
            Object firstCandidate = candidates.get(0);
            if (firstCandidate instanceof Map<?, ?> candidateMap) {
                Object finishReason = candidateMap.get("finishReason");
                if ("SAFETY".equals(finishReason) || "RECITATION".equals(finishReason)) {
                    throw new GeminiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "content_filtered",
                        "Caption generation was filtered by Gemini safety policies."
                    );
                }

                Object contentObj = candidateMap.get("content");
                if (contentObj instanceof Map<?, ?> contentMap) {
                    Object partsObj = contentMap.get("parts");
                    if (partsObj instanceof List<?> parts && !parts.isEmpty()) {
                        StringBuilder sb = new StringBuilder();
                        for (Object part : parts) {
                            if (part instanceof Map<?, ?> partMap && partMap.get("text") instanceof String text) {
                                sb.append(text);
                            }
                        }
                        String caption = cleanGeneratedCaption(sb.toString());
                        if (!caption.isBlank()) {
                            return caption;
                        }
                    }
                }
            }
        }

        if (response != null && response.get("promptFeedback") instanceof Map<?, ?> feedbackMap) {
            Object blockReason = feedbackMap.get("blockReason");
            if (blockReason != null) {
                throw new GeminiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "content_filtered",
                    "The prompt was blocked by Gemini content policy: " + blockReason
                );
            }
        }

        throw new GeminiException(
            HttpStatus.BAD_GATEWAY,
            "invalid_response",
            "Gemini AI returned an empty or invalid response."
        );
    }

    private String buildPrompt(String userPrompt, String tone, String platform) {
        String resolvedTone = (tone != null && !tone.isBlank()) ? tone.trim() : "Professional";

        if (platform == null || platform.isBlank() || "ALL".equalsIgnoreCase(platform.trim()) || "UNIVERSAL".equalsIgnoreCase(platform.trim())) {
            return String.format(
                "You are an expert social media copywriter. Write an engaging, versatile social media caption that can be adapted across LinkedIn, Instagram, Facebook, and X.\n\n" +
                "Tone of Voice: %s\n" +
                "Topic / Key Message: %s\n\n" +
                "Instructions:\n" +
                "- Return ONLY the final caption text ready to be published.\n" +
                "- Do not include meta-commentary, introductory text, conversational remarks, or enclosing quotes.\n" +
                "- Keep the copy punchy, compelling, and platform-independent.",
                resolvedTone,
                userPrompt.trim()
            );
        }

        String resolvedPlatform = resolvePlatformName(platform);

        return String.format(
            "You are an expert social media copywriter. Write a high-converting, platform-tailored social media post caption.\n\n" +
            "Target Platform: %s\n" +
            "Tone of Voice: %s\n" +
            "Topic / Key Message: %s\n\n" +
            "Instructions:\n" +
            "- Return ONLY the final caption text ready to be published.\n" +
            "- Do not include meta-commentary, introductory text, conversational remarks, or enclosing quotes.\n" +
            "- Follow platform-specific best practices, optimal lengths, and formatting style.",
            resolvedPlatform,
            resolvedTone,
            userPrompt.trim()
        );
    }

    private String resolvePlatformName(String platform) {
        if (platform == null || platform.isBlank()) {
            return "General Social Media";
        }
        String p = platform.trim();
        String upper = p.toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "TWITTER", "X", "X / TWITTER" -> "X / Twitter (concise, max 280 characters)";
            case "LINKEDIN" -> "LinkedIn (professional, clear line breaks, engaging hooks)";
            case "INSTAGRAM" -> "Instagram (visually engaging, relatable, includes hashtags)";
            case "FACEBOOK" -> "Facebook (community-focused, conversational)";
            case "YOUTUBE" -> "YouTube (compelling description)";
            default -> p;
        };
    }

    private String cleanGeneratedCaption(String text) {
        if (text == null) {
            return "";
        }
        String cleaned = text.trim();
        if (cleaned.startsWith("```") && cleaned.endsWith("```")) {
            cleaned = cleaned.substring(3, cleaned.length() - 3).trim();
            if (cleaned.startsWith("markdown") || cleaned.startsWith("text")) {
                int firstNewline = cleaned.indexOf('\n');
                if (firstNewline != -1) {
                    cleaned = cleaned.substring(firstNewline + 1).trim();
                }
            }
        }
        if (cleaned.length() >= 2 && cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
            cleaned = cleaned.substring(1, cleaned.length() - 1).trim();
        }
        return cleaned;
    }

    @SuppressWarnings("unchecked")
    private void handleGeminiError(RestClientResponseException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String extractedMessage = null;
        String errorStatus = null;

        try {
            Map<String, Object> errorBody = ex.getResponseBodyAs(Map.class);
            if (errorBody != null && errorBody.get("error") instanceof Map<?, ?> errMap) {
                if (errMap.get("message") != null) {
                    extractedMessage = String.valueOf(errMap.get("message"));
                }
                if (errMap.get("status") != null) {
                    errorStatus = String.valueOf(errMap.get("status"));
                }
            }
        } catch (Exception ignored) {}

        String safeMessage = sanitizeErrorMessage(extractedMessage, "Gemini API request failed (" + status.value() + ")");

        if (status == HttpStatus.UNAUTHORIZED || (status == HttpStatus.BAD_REQUEST && "API_KEY_INVALID".equalsIgnoreCase(errorStatus))) {
            throw new GeminiException(HttpStatus.BAD_GATEWAY, "authentication_error", "Invalid Gemini API key configured in backend environment.");
        } else if (status == HttpStatus.TOO_MANY_REQUESTS || "RESOURCE_EXHAUSTED".equalsIgnoreCase(errorStatus)) {
            throw new GeminiException(HttpStatus.TOO_MANY_REQUESTS, "quota_exceeded", "Gemini API quota exceeded or rate limit reached. Please try again later.");
        } else if (status == HttpStatus.NOT_FOUND) {
            throw new GeminiException(HttpStatus.BAD_GATEWAY, "model_not_found", "Requested Gemini AI model is currently unavailable.");
        } else if (status.is4xxClientError()) {
            throw new GeminiException(HttpStatus.BAD_REQUEST, "invalid_request", "Invalid request to Gemini AI: " + safeMessage);
        }

        throw new GeminiException(HttpStatus.BAD_GATEWAY, "gemini_api_error", safeMessage);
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
}
