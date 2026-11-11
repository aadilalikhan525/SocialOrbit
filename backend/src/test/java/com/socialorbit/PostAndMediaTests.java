package com.socialorbit;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialorbit.dto.PostRequest;
import com.socialorbit.dto.RegisterRequest;
import com.socialorbit.dto.ZernioPublishResult;
import com.socialorbit.entity.Post;
import com.socialorbit.entity.PostStatus;
import com.socialorbit.entity.SocialAccount;
import com.socialorbit.entity.User;
import com.socialorbit.exception.ZernioException;
import com.socialorbit.repository.PostRepository;
import com.socialorbit.repository.SocialAccountRepository;
import com.socialorbit.repository.UserRepository;
import com.socialorbit.service.ZernioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class PostAndMediaTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SocialAccountRepository socialAccountRepository;

    @Autowired
    private PostRepository postRepository;

    @MockitoBean
    private ZernioService zernioService;

    @MockitoBean
    private Cloudinary cloudinary;

    private Uploader mockUploader;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private MockMvc mockMvc;
    private String jwtToken;
    private User testUser;

    // Minimal valid 1x1 pixel PNG bytes
    private static final byte[] VALID_PNG_BYTES = new byte[]{
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte) 0xC4,
        (byte) 0x89, 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
        0x54, 0x78, (byte) 0x9C, 0x63, 0x00, 0x01, 0x00, 0x00,
        0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, (byte) 0xB4, 0x00,
        0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte) 0xAE,
        0x42, 0x60, (byte) 0x82
    };

    // Minimal valid JPEG header bytes
    private static final byte[] VALID_JPG_BYTES = new byte[]{
        (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
        0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
    };

    // Minimal valid WEBP header bytes
    private static final byte[] VALID_WEBP_BYTES = new byte[]{
        'R', 'I', 'F', 'F', 0x20, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P', 'V', 'P', '8'
    };

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        mockUploader = mock(Uploader.class);
        when(cloudinary.uploader()).thenReturn(mockUploader);

        postRepository.deleteAll();
        socialAccountRepository.deleteAll();
        userRepository.deleteAll();

        RegisterRequest register = new RegisterRequest("author@socialorbit.io", "Passw0rd!123", "Post Author");
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)))
            .andExpect(status().isCreated())
            .andReturn();

        jwtToken = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
        testUser = userRepository.findByEmail("author@socialorbit.io").orElseThrow();
    }

    private SocialAccount createConnectedAccount(String platform, String zernioAccountId, String accountName) {
        SocialAccount acc = new SocialAccount();
        acc.setUser(testUser);
        acc.setPlatform(platform);
        acc.setPlatformUserId(zernioAccountId);
        acc.setZernioAccountId(zernioAccountId);
        acc.setAccountName(accountName);
        acc.setStatus("CONNECTED");
        return socialAccountRepository.save(acc);
    }

    @Test
    void testUploadImageUnauthenticatedFails() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "test.png", "image/png", VALID_PNG_BYTES);

        mockMvc.perform(multipart("/api/media/upload").file(file))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void testUploadPngImageSuccess() throws Exception {
        when(mockUploader.upload(any(byte[].class), any(Map.class)))
            .thenReturn(Map.of(
                "secure_url", "https://res.cloudinary.com/test-cloud/image/upload/v12345/banner.png",
                "public_id", "socialorbit/posts/banner"
            ));

        MockMultipartFile file = new MockMultipartFile("file", "banner.png", "image/png", VALID_PNG_BYTES);

        MvcResult result = mockMvc.perform(multipart("/api/media/upload")
                .file(file)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.url").value("https://res.cloudinary.com/test-cloud/image/upload/v12345/banner.png"))
            .andExpect(jsonPath("$.filename").value("socialorbit/posts/banner"))
            .andExpect(jsonPath("$.contentType").value("image/png"))
            .andReturn();

        String mediaUrl = objectMapper.readTree(result.getResponse().getContentAsString()).get("url").asText();
        assertThat(mediaUrl).startsWith("https://res.cloudinary.com/");
    }

    @Test
    void testUploadJpgImageSuccess() throws Exception {
        when(mockUploader.upload(any(byte[].class), any(Map.class)))
            .thenReturn(Map.of(
                "secure_url", "https://res.cloudinary.com/test-cloud/image/upload/v12345/photo.jpg",
                "public_id", "socialorbit/posts/photo"
            ));

        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", VALID_JPG_BYTES);

        mockMvc.perform(multipart("/api/media/upload")
                .file(file)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.url").value("https://res.cloudinary.com/test-cloud/image/upload/v12345/photo.jpg"))
            .andExpect(jsonPath("$.filename").value("socialorbit/posts/photo"));
    }

    @Test
    void testUploadWebpImageSuccess() throws Exception {
        when(mockUploader.upload(any(byte[].class), any(Map.class)))
            .thenReturn(Map.of(
                "secure_url", "https://res.cloudinary.com/test-cloud/image/upload/v12345/graphic.webp",
                "public_id", "socialorbit/posts/graphic"
            ));

        MockMultipartFile file = new MockMultipartFile("file", "graphic.webp", "image/webp", VALID_WEBP_BYTES);

        mockMvc.perform(multipart("/api/media/upload")
                .file(file)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.url").value("https://res.cloudinary.com/test-cloud/image/upload/v12345/graphic.webp"))
            .andExpect(jsonPath("$.filename").value("socialorbit/posts/graphic"));
    }

    @Test
    void testUploadCloudinaryFailureHandlesGracefully() throws Exception {
        when(mockUploader.upload(any(byte[].class), any(Map.class)))
            .thenThrow(new java.io.IOException("Cloudinary connection timeout"));

        MockMultipartFile file = new MockMultipartFile("file", "timeout.png", "image/png", VALID_PNG_BYTES);

        mockMvc.perform(multipart("/api/media/upload")
                .file(file)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Failed to upload image to Cloudinary")));
    }

    @Test
    void testUploadUnsupportedFormatFails() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "document.pdf", "application/pdf", new byte[]{1, 2, 3, 4});

        mockMvc.perform(multipart("/api/media/upload")
                .file(file)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Allowed formats")));
    }

    @Test
    void testUploadOversizedImageFails() throws Exception {
        // 11MB file (exceeds default 10MB limit)
        byte[] oversized = new byte[11 * 1024 * 1024];
        System.arraycopy(VALID_PNG_BYTES, 0, oversized, 0, VALID_PNG_BYTES.length);

        MockMultipartFile file = new MockMultipartFile("file", "huge.png", "image/png", oversized);

        mockMvc.perform(multipart("/api/media/upload")
                .file(file)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void testServeMediaNonExistentReturns404() throws Exception {
        mockMvc.perform(get("/api/media/nonexistent-file-id.png"))
            .andExpect(status().isNotFound());
    }

    @Test
    void testServeMediaPathTraversalBlocked() throws Exception {
        mockMvc.perform(get("/api/media/..%2F..%2Fetc%2Fpasswd.png"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void testCreateTextOnlyPostSuccess() throws Exception {
        PostRequest request = new PostRequest(
            "Just launched our new product version! 🚀",
            null,
            "TWITTER,LINKEDIN",
            "DRAFT",
            null
        );

        mockMvc.perform(post("/api/posts")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.content").value("Just launched our new product version! 🚀"))
            .andExpect(jsonPath("$.mediaUrl").doesNotExist())
            .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void testCreateImageOnlyPostSuccess() throws Exception {
        PostRequest request = new PostRequest(
            "",
            "/api/media/sample-uploaded-image.png",
            "INSTAGRAM",
            "DRAFT",
            null
        );

        mockMvc.perform(post("/api/posts")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.content").value(""))
            .andExpect(jsonPath("$.mediaUrl").value("/api/media/sample-uploaded-image.png"))
            .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void testCreateTextPlusImagePostSuccess() throws Exception {
        PostRequest request = new PostRequest(
            "Check out our new visual infographics!",
            "/api/media/infographic.png",
            "LINKEDIN,FACEBOOK",
            "DRAFT",
            null
        );

        mockMvc.perform(post("/api/posts")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.content").value("Check out our new visual infographics!"))
            .andExpect(jsonPath("$.mediaUrl").value("/api/media/infographic.png"))
            .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void testCreateEmptyPostFails() throws Exception {
        PostRequest request = new PostRequest("", null, "TWITTER", "DRAFT", null);

        mockMvc.perform(post("/api/posts")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("either text content or an image")));
    }

    @Test
    void testPostCrudAndPublishLifecycle() throws Exception {
        createConnectedAccount("TWITTER", "zacc_tw_123", "X Author");

        ZernioPublishResult mockResult = new ZernioPublishResult(
            "zpost_111",
            "published",
            Map.of("TWITTER", new ZernioPublishResult.PlatformResult("TWITTER", "published", "tw_post_1", "https://x.com/post/1", null)),
            "{\"zernioPostId\":\"zpost_111\",\"status\":\"published\",\"platforms\":{\"TWITTER\":{\"status\":\"published\",\"platformPostId\":\"tw_post_1\"}}}",
            null
        );
        when(zernioService.publishPost(any(), any(), any(), any())).thenReturn(mockResult);

        // 1. Create a post
        String createJson = """
            {
              "content": "Scheduled announcement",
              "mediaUrl": "/api/media/banner.png",
              "targetPlatforms": "TWITTER",
              "status": "SCHEDULED",
              "scheduledAt": "2026-11-10T12:00:00Z"
            }
            """;

        MvcResult createResult = mockMvc.perform(post("/api/posts")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(createJson))
            .andExpect(status().isCreated())
            .andReturn();

        long postId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // 2. Fetch list of posts
        mockMvc.perform(get("/api/posts")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));

        // 3. Filter by status
        mockMvc.perform(get("/api/posts?status=SCHEDULED")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/posts?status=PUBLISHED")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        // 4. Update the post
        PostRequest updateReq = new PostRequest("Updated announcement content", "/api/media/banner2.png", "TWITTER", "DRAFT", null);
        mockMvc.perform(put("/api/posts/" + postId)
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateReq)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").value("Updated announcement content"))
            .andExpect(jsonPath("$.mediaUrl").value("/api/media/banner2.png"));

        // 5. Publish post immediately
        mockMvc.perform(post("/api/posts/" + postId + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"))
            .andExpect(jsonPath("$.publishedAt").isString())
            .andExpect(jsonPath("$.externalPostIds").isString());

        // 6. Delete post
        mockMvc.perform(delete("/api/posts/" + postId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        // 7. Verify post is deleted
        mockMvc.perform(get("/api/posts/" + postId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNotFound());
    }

    @Test
    void testPublishLinkedInFacebookInstagramSuccess() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        createConnectedAccount("FACEBOOK", "zacc_fb_2", "FB Brand Page");
        createConnectedAccount("INSTAGRAM", "zacc_ig_3", "IG Business");

        ZernioPublishResult mockResult = new ZernioPublishResult(
            "zernio_post_multi_123",
            "published",
            Map.of(
                "LINKEDIN", new ZernioPublishResult.PlatformResult("LINKEDIN", "published", "urn:li:share:987", "https://linkedin.com/feed/update/urn:li:share:987", null),
                "FACEBOOK", new ZernioPublishResult.PlatformResult("FACEBOOK", "published", "fb_987", "https://facebook.com/posts/987", null),
                "INSTAGRAM", new ZernioPublishResult.PlatformResult("INSTAGRAM", "published", "ig_987", "https://instagram.com/p/987", null)
            ),
            "{\"zernioPostId\":\"zernio_post_multi_123\",\"status\":\"published\",\"platforms\":{\"LINKEDIN\":{\"status\":\"published\",\"platformPostUrl\":\"https://linkedin.com/feed/update/urn:li:share:987\"},\"FACEBOOK\":{\"status\":\"published\",\"platformPostUrl\":\"https://facebook.com/posts/987\"},\"INSTAGRAM\":{\"status\":\"published\",\"platformPostUrl\":\"https://instagram.com/p/987\"}}}",
            null
        );

        when(zernioService.publishPost(any(), eq("Multi-channel product launch!"), eq("/api/media/launch.png"), any()))
            .thenReturn(mockResult);

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Multi-channel product launch!");
        post.setMediaUrl("/api/media/launch.png");
        post.setTargetPlatforms("LINKEDIN,FACEBOOK,INSTAGRAM");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(saved.getId()))
            .andExpect(jsonPath("$.status").value("PUBLISHED"))
            .andExpect(jsonPath("$.publishedAt").isString())
            .andExpect(jsonPath("$.externalPostIds").value(org.hamcrest.Matchers.containsString("zernio_post_multi_123")))
            .andExpect(jsonPath("$.externalPostIds").value(org.hamcrest.Matchers.containsString("linkedin.com")))
            .andExpect(jsonPath("$.errorMessage").doesNotExist());

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(verified.getPublishedAt()).isNotNull();
        assertThat(verified.getExternalPostIds()).contains("zernio_post_multi_123");
    }

    @Test
    void testPublishMissingConnectedAccountsFails() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        // FACEBOOK and INSTAGRAM are NOT connected

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Trying to publish to unconnected channels");
        post.setTargetPlatforms("LINKEDIN,FACEBOOK,INSTAGRAM");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Missing active connected account")))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("FACEBOOK")))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("INSTAGRAM")));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.FAILED);
        assertThat(verified.getErrorMessage()).contains("Missing active connected account");

        // Ensure Zernio was never called
        verify(zernioService, never()).publishPost(any(), any(), any(), any());
    }

    @Test
    void testPublishZernioApiFailureMarksPostFailed() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");

        when(zernioService.publishPost(any(), any(), any(), any()))
            .thenThrow(new ZernioException(HttpStatus.BAD_GATEWAY, "zernio_publish_error", "Zernio publishing service timeout."));

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("This will fail externally");
        post.setTargetPlatforms("LINKEDIN");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Zernio publishing service timeout.")));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.FAILED);
        assertThat(verified.getErrorMessage()).contains("Zernio publishing service timeout.");
    }

    @Test
    void testPublishPartialFailureMarksPostFailed() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        createConnectedAccount("FACEBOOK", "zacc_fb_2", "Facebook Page");

        ZernioPublishResult mockPartialResult = new ZernioPublishResult(
            "zernio_part_456",
            "partially_published",
            Map.of(
                "LINKEDIN", new ZernioPublishResult.PlatformResult("LINKEDIN", "published", "li_ok_123", "https://linkedin.com/post", null),
                "FACEBOOK", new ZernioPublishResult.PlatformResult("FACEBOOK", "failed", null, null, "Page token expired")
            ),
            "{\"zernioPostId\":\"zernio_part_456\",\"status\":\"partially_published\",\"platforms\":{\"LINKEDIN\":{\"status\":\"published\"},\"FACEBOOK\":{\"status\":\"failed\",\"error\":\"Page token expired\"}}}",
            "FACEBOOK: Page token expired"
        );

        when(zernioService.publishPost(any(), any(), any(), any())).thenReturn(mockPartialResult);

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Partial publishing test");
        post.setTargetPlatforms("LINKEDIN,FACEBOOK");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Partially published: FACEBOOK: Page token expired")));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.FAILED);
        assertThat(verified.getErrorMessage()).contains("Partially published: FACEBOOK: Page token expired");
        assertThat(verified.getExternalPostIds()).contains("zernio_part_456");
    }

    @Test
    void testDuplicatePublishingProtectionFails() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Already published content");
        post.setTargetPlatforms("LINKEDIN");
        post.setStatus(PostStatus.PUBLISHED);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("This post has already been published."));

        verify(zernioService, never()).publishPost(any(), any(), any(), any());
    }

    @Test
    void testPublishTextOnlyAndImagePosts() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");

        ZernioPublishResult mockResult = new ZernioPublishResult(
            "zpost_text_1",
            "published",
            Map.of("LINKEDIN", new ZernioPublishResult.PlatformResult("LINKEDIN", "published", "li_t_1", "https://linkedin.com/1", null)),
            "{\"status\":\"published\"}",
            null
        );
        when(zernioService.publishPost(any(), eq("Text only message"), eq(null), any())).thenReturn(mockResult);

        Post textPost = new Post();
        textPost.setUser(testUser);
        textPost.setContent("Text only message");
        textPost.setTargetPlatforms("LINKEDIN");
        textPost.setStatus(PostStatus.DRAFT);
        Post savedText = postRepository.save(textPost);

        mockMvc.perform(post("/api/posts/" + savedText.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        verify(zernioService, times(1)).publishPost(any(), eq("Text only message"), eq(null), any());
    }

    @Test
    void testPublishZernioExceptionPersistsFailedWithoutUnexpectedRollback() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");

        when(zernioService.publishPost(any(), any(), any(), any()))
            .thenThrow(new ZernioException(HttpStatus.SERVICE_UNAVAILABLE, "configuration_error", "Zernio API key is not configured in backend environment. Please set ZERNIO_API_KEY."));

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Test regression for transaction rollback");
        post.setTargetPlatforms("LINKEDIN");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Zernio API key is not configured in backend environment.")))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Transaction silently rolled back"))));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.FAILED);
        assertThat(verified.getErrorMessage()).contains("Zernio API key is not configured in backend environment.");
    }

    @Test
    void testInstagramPublishRequiresMedia() throws Exception {
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Text only Instagram post without media");
        post.setTargetPlatforms("INSTAGRAM");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Instagram requires an image attachment")));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.FAILED);
        assertThat(verified.getErrorMessage()).contains("Instagram requires an image attachment");
    }

    @Test
    void testInstagramPublishWithMediaSuccess() throws Exception {
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        ZernioPublishResult mockResult = new ZernioPublishResult(
            "zpost_ig_1",
            "published",
            Map.of("INSTAGRAM", new ZernioPublishResult.PlatformResult("INSTAGRAM", "published", "ig_p_1", "https://instagram.com/p/1", null)),
            "{\"status\":\"published\"}",
            null
        );
        when(zernioService.publishPost(any(), eq("Photo caption"), eq("https://res.cloudinary.com/test-cloud/image/upload/v123/photo.jpg"), any()))
            .thenReturn(mockResult);

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Photo caption");
        post.setMediaUrl("https://res.cloudinary.com/test-cloud/image/upload/v123/photo.jpg");
        post.setTargetPlatforms("INSTAGRAM");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        verify(zernioService, times(1)).publishPost(any(), eq("Photo caption"), eq("https://res.cloudinary.com/test-cloud/image/upload/v123/photo.jpg"), any());
    }

    @Test
    void testLinkedInAndInstagramPublishUsesSameMediaUrl() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        String sharedMediaUrl = "https://res.cloudinary.com/test-cloud/image/upload/v123/shared.jpg";

        ZernioPublishResult mockResult = new ZernioPublishResult(
            "zpost_multi_1",
            "published",
            Map.of(
                "LINKEDIN", new ZernioPublishResult.PlatformResult("LINKEDIN", "published", "li_1", "https://linkedin.com/1", null),
                "INSTAGRAM", new ZernioPublishResult.PlatformResult("INSTAGRAM", "published", "ig_1", "https://instagram.com/1", null)
            ),
            "{\"status\":\"published\"}",
            null
        );
        when(zernioService.publishPost(any(), eq("Cross platform post"), eq(sharedMediaUrl), any()))
            .thenReturn(mockResult);

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Cross platform post");
        post.setMediaUrl(sharedMediaUrl);
        post.setTargetPlatforms("LINKEDIN,INSTAGRAM");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        verify(zernioService, times(1)).publishPost(any(), eq("Cross platform post"), eq(sharedMediaUrl), any());
    }

    @Test
    void testLegacyLocalMediaServingStillWorks() throws Exception {
        // Create a local legacy file in the configured upload directory
        java.nio.file.Path uploadDir = java.nio.file.Paths.get("target/test-uploads").toAbsolutePath().normalize();
        java.nio.file.Files.createDirectories(uploadDir);
        String legacyFilename = "legacy_test.png";
        java.nio.file.Files.write(uploadDir.resolve(legacyFilename), VALID_PNG_BYTES);

        mockMvc.perform(get("/api/media/" + legacyFilename))
            .andExpect(status().isOk())
            .andExpect(content().contentType("image/png"));
    }

    @Test
    void testPublishLinkedInPublishedAndInstagramProcessingMarksPostProcessing() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        String sharedMediaUrl = "https://res.cloudinary.com/test-cloud/image/upload/v123/shared.jpg";

        ZernioPublishResult mockResult = new ZernioPublishResult(
            "zpost_mixed_proc_1",
            "processing",
            Map.of(
                "LINKEDIN", new ZernioPublishResult.PlatformResult("LINKEDIN", "published", "li_1", "https://linkedin.com/1", null),
                "INSTAGRAM", new ZernioPublishResult.PlatformResult("INSTAGRAM", "processing", null, null, null)
            ),
            "{\"zernioPostId\":\"zpost_mixed_proc_1\",\"status\":\"processing\",\"platforms\":{\"LINKEDIN\":{\"status\":\"published\",\"platformPostId\":\"li_1\",\"platformPostUrl\":\"https://linkedin.com/1\"},\"INSTAGRAM\":{\"status\":\"processing\"}}}",
            null
        );
        when(zernioService.publishPost(any(), eq("Mixed status post"), eq(sharedMediaUrl), any()))
            .thenReturn(mockResult);

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Mixed status post");
        post.setMediaUrl(sharedMediaUrl);
        post.setTargetPlatforms("LINKEDIN,INSTAGRAM");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PROCESSING"));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.PROCESSING);
        assertThat(verified.getPublishedAt()).isNull();
        assertThat(verified.getErrorMessage()).isNull();
        assertThat(verified.getExternalPostIds()).contains("zpost_mixed_proc_1");
        assertThat(verified.getExternalPostIds()).contains("processing");
    }

    @Test
    void testPublishMixedWithProcessingAndFailureRemainsProcessing() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        String sharedMediaUrl = "https://res.cloudinary.com/test-cloud/image/upload/v123/shared.jpg";

        ZernioPublishResult mockResult = new ZernioPublishResult(
            "zpost_proc_and_fail_1",
            "processing",
            Map.of(
                "LINKEDIN", new ZernioPublishResult.PlatformResult("LINKEDIN", "failed", null, null, "LinkedIn token expired"),
                "INSTAGRAM", new ZernioPublishResult.PlatformResult("INSTAGRAM", "processing", null, null, null)
            ),
            "{\"zernioPostId\":\"zpost_proc_and_fail_1\",\"status\":\"processing\",\"platforms\":{\"LINKEDIN\":{\"status\":\"failed\",\"error\":\"LinkedIn token expired\"},\"INSTAGRAM\":{\"status\":\"processing\"}}}",
            "LINKEDIN: LinkedIn token expired"
        );
        when(zernioService.publishPost(any(), eq("Processing with error"), eq(sharedMediaUrl), any()))
            .thenReturn(mockResult);

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Processing with error");
        post.setMediaUrl(sharedMediaUrl);
        post.setTargetPlatforms("LINKEDIN,INSTAGRAM");
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PROCESSING"));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.PROCESSING);
        assertThat(verified.getErrorMessage()).contains("LinkedIn token expired");
    }

    @Test
    void testDuplicatePublishingPreventedWhileProcessing() throws Exception {
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Processing post cannot be published again");
        post.setMediaUrl("https://res.cloudinary.com/test-cloud/image/upload/v123/img.jpg");
        post.setTargetPlatforms("INSTAGRAM");
        post.setStatus(PostStatus.PROCESSING);
        post.setExternalPostIds("{\"zernioPostId\":\"zpost_active_1\",\"status\":\"processing\",\"platforms\":{\"INSTAGRAM\":{\"status\":\"processing\"}}}");
        Post saved = postRepository.save(post);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("This post is currently processing")));

        verify(zernioService, never()).publishPost(any(), any(), any(), any());
    }

    @Test
    void testSyncPostStatusTransitionsFromProcessingToPublished() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Async video/photo post");
        post.setMediaUrl("https://res.cloudinary.com/test-cloud/image/upload/v123/img.jpg");
        post.setTargetPlatforms("LINKEDIN,INSTAGRAM");
        post.setStatus(PostStatus.PROCESSING);
        post.setExternalPostIds("{\"zernioPostId\":\"zpost_to_sync_1\",\"status\":\"processing\",\"platforms\":{\"LINKEDIN\":{\"status\":\"published\",\"platformPostId\":\"li_1\",\"platformPostUrl\":\"https://linkedin.com/1\"},\"INSTAGRAM\":{\"status\":\"processing\"}}}");
        Post saved = postRepository.save(post);

        ZernioPublishResult syncResult = new ZernioPublishResult(
            "zpost_to_sync_1",
            "published",
            Map.of(
                "LINKEDIN", new ZernioPublishResult.PlatformResult("LINKEDIN", "published", "li_1", "https://linkedin.com/1", null),
                "INSTAGRAM", new ZernioPublishResult.PlatformResult("INSTAGRAM", "published", "ig_1", "https://instagram.com/1", null)
            ),
            "{\"zernioPostId\":\"zpost_to_sync_1\",\"status\":\"published\",\"platforms\":{\"LINKEDIN\":{\"status\":\"published\",\"platformPostId\":\"li_1\",\"platformPostUrl\":\"https://linkedin.com/1\"},\"INSTAGRAM\":{\"status\":\"published\",\"platformPostId\":\"ig_1\",\"platformPostUrl\":\"https://instagram.com/1\"}}}",
            null
        );
        when(zernioService.getPostStatus("zpost_to_sync_1")).thenReturn(syncResult);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/sync-status")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(verified.getPublishedAt()).isNotNull();
        assertThat(verified.getErrorMessage()).isNull();
        verify(zernioService, times(1)).getPostStatus("zpost_to_sync_1");
        verify(zernioService, never()).publishPost(any(), any(), any(), any());
    }

    @Test
    void testRetryFailedPostPublishesOnlyFailedPlatform() throws Exception {
        createConnectedAccount("LINKEDIN", "zacc_li_1", "LinkedIn Pro");
        createConnectedAccount("INSTAGRAM", "zacc_ig_1", "Instagram Creator");

        String sharedMediaUrl = "https://res.cloudinary.com/test-cloud/image/upload/v123/shared.jpg";

        Post post = new Post();
        post.setUser(testUser);
        post.setContent("Partially failed post");
        post.setMediaUrl(sharedMediaUrl);
        post.setTargetPlatforms("LINKEDIN,INSTAGRAM");
        post.setStatus(PostStatus.FAILED);
        post.setErrorMessage("INSTAGRAM: Network timeout during upload");
        post.setExternalPostIds("{\"zernioPostId\":\"zpost_part_1\",\"status\":\"failed\",\"platforms\":{\"LINKEDIN\":{\"status\":\"published\",\"platformPostId\":\"li_1\",\"platformPostUrl\":\"https://linkedin.com/1\"},\"INSTAGRAM\":{\"status\":\"failed\",\"error\":\"Network timeout during upload\"}}}");
        Post saved = postRepository.save(post);

        // When retrying, only INSTAGRAM should be submitted to Zernio
        ZernioPublishResult retryResult = new ZernioPublishResult(
            "zpost_part_retry",
            "published",
            Map.of(
                "INSTAGRAM", new ZernioPublishResult.PlatformResult("INSTAGRAM", "published", "ig_2", "https://instagram.com/2", null)
            ),
            "{\"zernioPostId\":\"zpost_part_retry\",\"status\":\"published\",\"platforms\":{\"INSTAGRAM\":{\"status\":\"published\",\"platformPostId\":\"ig_2\",\"platformPostUrl\":\"https://instagram.com/2\"}}}",
            null
        );

        when(zernioService.publishPost(
            any(),
            eq("Partially failed post"),
            eq(sharedMediaUrl),
            argThat(accounts -> accounts.size() == 1 && "INSTAGRAM".equals(accounts.get(0).getPlatform()))
        )).thenReturn(retryResult);

        mockMvc.perform(post("/api/posts/" + saved.getId() + "/publish")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        Post verified = postRepository.findById(saved.getId()).orElseThrow();
        assertThat(verified.getStatus()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(verified.getPublishedAt()).isNotNull();
        assertThat(verified.getErrorMessage()).isNull();
        // Check that externalPostIds preserved LINKEDIN from the previous attempt and merged the new INSTAGRAM
        assertThat(verified.getExternalPostIds()).contains("li_1");
        assertThat(verified.getExternalPostIds()).contains("ig_2");

        // Verify zernioService was called ONLY for INSTAGRAM
        verify(zernioService, times(1)).publishPost(
            any(),
            eq("Partially failed post"),
            eq(sharedMediaUrl),
            argThat(accounts -> accounts.stream().noneMatch(a -> "LINKEDIN".equals(a.getPlatform())))
        );
    }
}
