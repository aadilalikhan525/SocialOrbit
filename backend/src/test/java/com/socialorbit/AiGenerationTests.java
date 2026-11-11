package com.socialorbit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialorbit.dto.AiGenerateRequest;
import com.socialorbit.dto.AiGenerateResponse;
import com.socialorbit.dto.RegisterRequest;
import com.socialorbit.exception.GeminiException;
import com.socialorbit.repository.UserRepository;
import com.socialorbit.service.GeminiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class AiGenerationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private GeminiService geminiService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;
    private String jwtToken;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
        userRepository.deleteAll();

        RegisterRequest register = new RegisterRequest("creator@socialorbit.io", "Passw0rd!123", "AI Creator");
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)))
            .andExpect(status().isCreated())
            .andReturn();

        jwtToken = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void testGenerateCaptionUnauthenticatedFails() throws Exception {
        AiGenerateRequest request = new AiGenerateRequest("Announcing our new feature", "Professional", "TWITTER");

        mockMvc.perform(post("/api/ai/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    void testGenerateCaptionBlankPromptFailsValidation() throws Exception {
        AiGenerateRequest request = new AiGenerateRequest("", "Professional", "TWITTER");

        mockMvc.perform(post("/api/ai/generate")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void testGenerateCaptionAuthenticatedSuccessWithoutPlatform() throws Exception {
        AiGenerateRequest request = new AiGenerateRequest("Excited to launch our product", "Professional", null);
        when(geminiService.generateCaption(any(AiGenerateRequest.class)))
            .thenReturn(new AiGenerateResponse("🚀 Excited to announce our newest product launch!"));

        mockMvc.perform(post("/api/ai/generate")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.caption").value("🚀 Excited to announce our newest product launch!"));
    }

    @Test
    void testAllFiveVoiceAndToneOptionsWithoutPlatform() {
        String[] tones = {"Professional", "Casual", "Engaging", "Educational", "Witty"};
        for (String tone : tones) {
            RestClient.Builder builder = RestClient.builder();
            MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
            RestClient restClient = builder.build();

            GeminiService service = new GeminiService("test-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", restClient);

            String mockResponseBody = String.format("""
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [{ "text": "Generated %s caption" }]
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """, tone);

            server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-api-key"))
                .andRespond(withSuccess(mockResponseBody, MediaType.APPLICATION_JSON));

            AiGenerateResponse response = service.generateCaption(new AiGenerateRequest("Company update", tone, null));
            assertThat(response).isNotNull();
            assertThat(response.caption()).isEqualTo("Generated " + tone + " caption");

            server.verify();
        }
    }

    @Test
    void testGeminiServiceWithHashtagsIncludedAndExcluded() {
        // Test with hashtags in prompt
        {
            RestClient.Builder builder = RestClient.builder();
            MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
            RestClient restClient = builder.build();
            GeminiService service = new GeminiService("test-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", restClient);

            String mockBody = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [{ "text": "AI update with hashtags #Tech #SaaS" }]
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """;

            server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(mockBody, MediaType.APPLICATION_JSON));

            AiGenerateResponse response = service.generateCaption(new AiGenerateRequest("AI update (include relevant hashtags)", "Engaging", null));
            assertThat(response.caption()).contains("#Tech");
            server.verify();
        }

        // Test without hashtags in prompt
        {
            RestClient.Builder builder = RestClient.builder();
            MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
            RestClient restClient = builder.build();
            GeminiService service = new GeminiService("test-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", restClient);

            String mockBody = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [{ "text": "Clean AI update without any hashtags" }]
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """;

            server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(mockBody, MediaType.APPLICATION_JSON));

            AiGenerateResponse response = service.generateCaption(new AiGenerateRequest("AI update", "Engaging", null));
            assertThat(response.caption()).doesNotContain("#");
            server.verify();
        }
    }

    @Test
    void testGenerateCaptionAuthenticatedSuccess() throws Exception {
        AiGenerateRequest request = new AiGenerateRequest("Excited to launch our product", "Professional", "X / Twitter");
        when(geminiService.generateCaption(any(AiGenerateRequest.class)))
            .thenReturn(new AiGenerateResponse("🚀 Excited to announce our newest product launch! #Innovation"));

        mockMvc.perform(post("/api/ai/generate")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.caption").value("🚀 Excited to announce our newest product launch! #Innovation"));
    }

    @Test
    void testGenerateCaptionMissingApiKeyReturnsServiceUnavailable() throws Exception {
        AiGenerateRequest request = new AiGenerateRequest("Excited to launch", "Casual", "LINKEDIN");
        when(geminiService.generateCaption(any(AiGenerateRequest.class)))
            .thenThrow(new GeminiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "configuration_error",
                "Gemini API key is not configured in backend environment. Please set GEMINI_API_KEY."
            ));

        mockMvc.perform(post("/api/ai/generate")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.status").value(503))
            .andExpect(jsonPath("$.message").value("Gemini API key is not configured in backend environment. Please set GEMINI_API_KEY."))
            .andExpect(jsonPath("$.details.type").value("configuration_error"));
    }

    @Test
    void testGeminiServiceWithMockRestServiceServer() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        GeminiService service = new GeminiService("test-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", restClient);

        String mockResponseBody = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "Empowering creators worldwide with SocialOrbit! #SaaS"
                      }
                    ],
                    "role": "model"
                  },
                  "finishReason": "STOP"
                }
              ]
            }
            """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("x-goog-api-key", "test-api-key"))
            .andRespond(withSuccess(mockResponseBody, MediaType.APPLICATION_JSON));

        AiGenerateResponse response = service.generateCaption(new AiGenerateRequest("Empowering creators", "Engaging", "TWITTER"));
        assertThat(response).isNotNull();
        assertThat(response.caption()).isEqualTo("Empowering creators worldwide with SocialOrbit! #SaaS");

        server.verify();
    }

    @Test
    void testGeminiServiceMissingApiKeyThrows() {
        GeminiService unconfigured = new GeminiService("", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", RestClient.builder().build());

        assertThatThrownBy(() -> unconfigured.generateCaption(new AiGenerateRequest("test prompt", "Professional", "TWITTER")))
            .isInstanceOf(GeminiException.class)
            .hasMessageContaining("Gemini API key is not configured in backend environment");
    }

    @Test
    void testGeminiServiceQuotaExceededThrows429() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        GeminiService service = new GeminiService("test-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", restClient);

        String errorBody = """
            {
              "error": {
                "code": 429,
                "message": "Resource has been exhausted (e.g. check quota).",
                "status": "RESOURCE_EXHAUSTED"
              }
            }
            """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body(errorBody).contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.generateCaption(new AiGenerateRequest("test prompt", "Professional", "TWITTER")))
            .isInstanceOf(GeminiException.class)
            .hasMessageContaining("quota exceeded")
            .satisfies(e -> {
                GeminiException ge = (GeminiException) e;
                assertThat(ge.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                assertThat(ge.getErrorType()).isEqualTo("quota_exceeded");
            });

        server.verify();
    }

    @Test
    void testGeminiServiceSafetyPolicyFilteredThrows422() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        GeminiService service = new GeminiService("test-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", restClient);

        String safetyBody = """
            {
              "candidates": [
                {
                  "finishReason": "SAFETY",
                  "content": {
                    "parts": []
                  }
                }
              ]
            }
            """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(safetyBody, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.generateCaption(new AiGenerateRequest("sensitive prompt", "Professional", "TWITTER")))
            .isInstanceOf(GeminiException.class)
            .hasMessageContaining("safety policies")
            .satisfies(e -> {
                GeminiException ge = (GeminiException) e;
                assertThat(ge.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                assertThat(ge.getErrorType()).isEqualTo("content_filtered");
            });

        server.verify();
    }

    @Test
    void testGeminiServiceUsesConfiguredModelInApiUrl() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        String customModel = "custom-gemini-model";
        GeminiService service = new GeminiService("test-api-key", customModel, "https://generativelanguage.googleapis.com", restClient);

        assertThat(service.getModel()).isEqualTo(customModel);

        String mockResponseBody = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [{ "text": "Post generated with custom model" }]
                  },
                  "finishReason": "STOP"
                }
              ]
            }
            """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/custom-gemini-model:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("x-goog-api-key", "test-api-key"))
            .andRespond(withSuccess(mockResponseBody, MediaType.APPLICATION_JSON));

        AiGenerateResponse response = service.generateCaption(new AiGenerateRequest("test prompt", "Professional", "TWITTER"));
        assertThat(response.caption()).isEqualTo("Post generated with custom model");

        server.verify();
    }

    @Test
    void testGeminiServiceDefaultModelFallback() {
        GeminiService serviceWithNull = new GeminiService("test-api-key", null, "https://generativelanguage.googleapis.com", RestClient.builder().build());
        assertThat(serviceWithNull.getModel()).isEqualTo("gemini-3.5-flash-lite");

        GeminiService serviceWithBlank = new GeminiService("test-api-key", "   ", "https://generativelanguage.googleapis.com", RestClient.builder().build());
        assertThat(serviceWithBlank.getModel()).isEqualTo("gemini-3.5-flash-lite");
    }

    @Test
    void testGeminiServiceModelNotFoundThrowsWithoutOutdatedFallback() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        GeminiService service = new GeminiService("test-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com", restClient);

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.NOT_FOUND)
                .body("{\"error\":{\"code\":404,\"message\":\"models/gemini-3.5-flash-lite is not found\",\"status\":\"NOT_FOUND\"}}")
                .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.generateCaption(new AiGenerateRequest("test prompt", "Professional", "TWITTER")))
            .isInstanceOf(GeminiException.class)
            .hasMessageContaining("Requested Gemini AI model is currently unavailable")
            .satisfies(e -> {
                GeminiException ge = (GeminiException) e;
                assertThat(ge.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
                assertThat(ge.getErrorType()).isEqualTo("model_not_found");
            });

        server.verify();
    }
}
