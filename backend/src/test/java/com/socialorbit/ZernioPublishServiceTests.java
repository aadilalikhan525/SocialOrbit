package com.socialorbit;

import com.socialorbit.dto.ZernioPublishResult;
import com.socialorbit.entity.SocialAccount;
import com.socialorbit.entity.User;
import com.socialorbit.exception.BadRequestException;
import com.socialorbit.exception.ZernioException;
import com.socialorbit.repository.SocialAccountRepository;
import com.socialorbit.repository.UserRepository;
import com.socialorbit.service.ZernioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@SpringBootTest
class ZernioPublishServiceTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SocialAccountRepository socialAccountRepository;

    private ZernioService zernioService;
    private MockRestServiceServer mockServer;
    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        ReflectionTestUtils.setField(testUser, "id", 100L);
        testUser.setEmail("publish-tester@socialorbit.io");
        testUser.setFullName("Publish Tester");
        testUser.setZernioProfileId("prof_100");

        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        zernioService = new ZernioService(
            userRepository,
            socialAccountRepository,
            "test_zernio_key_12345",
            "https://zernio.com/api",
            "https://app.socialorbit.io"
        );
        ReflectionTestUtils.setField(zernioService, "restClient", restClient);
    }

    private SocialAccount buildAccount(String platform, String zernioAccountId) {
        SocialAccount acc = new SocialAccount();
        acc.setUser(testUser);
        acc.setPlatform(platform);
        acc.setZernioAccountId(zernioAccountId);
        acc.setAccountName("Tester " + platform);
        acc.setStatus("CONNECTED");
        return acc;
    }

    @Test
    void testPublishPostSuccessWithMediaAndPlatforms() {
        List<SocialAccount> accounts = List.of(
            buildAccount("LINKEDIN", "acc_li_11"),
            buildAccount("FACEBOOK", "acc_fb_22"),
            buildAccount("INSTAGRAM", "acc_ig_33")
        );

        String mockZernioResponse = """
            {
              "post": {
                "_id": "zpost_999",
                "status": "published",
                "platforms": [
                  {
                    "platform": "linkedin",
                    "status": "published",
                    "platformPostId": "urn:li:share:111",
                    "platformPostUrl": "https://linkedin.com/feed/update/urn:li:share:111"
                  },
                  {
                    "platform": "facebook",
                    "status": "published",
                    "platformPostId": "fb_222",
                    "platformPostUrl": "https://facebook.com/posts/222"
                  },
                  {
                    "platform": "instagram",
                    "status": "published",
                    "platformPostId": "ig_333",
                    "platformPostUrl": "https://instagram.com/p/333"
                  }
                ]
              }
            }
            """;

        mockServer.expect(requestTo("https://zernio.com/api/v1/posts"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Bearer test_zernio_key_12345"))
            .andExpect(header("Content-Type", "application/json"))
            .andExpect(jsonPath("$.content").value("Exciting news!"))
            .andExpect(jsonPath("$.publishNow").value(true))
            .andExpect(jsonPath("$.mediaItems[0].type").value("image"))
            .andExpect(jsonPath("$.mediaItems[0].url").value("https://app.socialorbit.io/api/media/banner.png"))
            .andExpect(jsonPath("$.platforms[0].platform").value("linkedin"))
            .andExpect(jsonPath("$.platforms[0].accountId").value("acc_li_11"))
            .andExpect(jsonPath("$.platforms[1].platform").value("facebook"))
            .andExpect(jsonPath("$.platforms[1].accountId").value("acc_fb_22"))
            .andExpect(jsonPath("$.platforms[2].platform").value("instagram"))
            .andExpect(jsonPath("$.platforms[2].accountId").value("acc_ig_33"))
            .andRespond(withStatus(HttpStatus.CREATED)
                .contentType(MediaType.APPLICATION_JSON)
                .body(mockZernioResponse));

        ZernioPublishResult result = zernioService.publishPost(testUser, "Exciting news!", "/api/media/banner.png", accounts);

        mockServer.verify();
        assertThat(result.isFullySuccessful()).isTrue();
        assertThat(result.zernioPostId()).isEqualTo("zpost_999");
        assertThat(result.platformResults()).hasSize(3);
        assertThat(result.platformResults().get("LINKEDIN").platformPostUrl()).contains("urn:li:share:111");
        assertThat(result.platformResults().get("FACEBOOK").platformPostId()).isEqualTo("fb_222");
    }

    @Test
    void testPublishPostEmptyAccountsFails() {
        assertThatThrownBy(() -> zernioService.publishPost(testUser, "Test", null, Collections.emptyList()))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("At least one target social account");
    }

    @Test
    void testPublishPostZernioReturnsHttpError() {
        List<SocialAccount> accounts = List.of(buildAccount("LINKEDIN", "acc_li_11"));

        String errorResponse = """
            {
              "error": "Account authorization expired. Please reconnect.",
              "type": "invalid_grant"
            }
            """;

        mockServer.expect(requestTo("https://zernio.com/api/v1/posts"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(errorResponse));

        assertThatThrownBy(() -> zernioService.publishPost(testUser, "Test", null, accounts))
            .isInstanceOf(ZernioException.class)
            .hasMessageContaining("Account authorization expired");

        mockServer.verify();
    }
}
