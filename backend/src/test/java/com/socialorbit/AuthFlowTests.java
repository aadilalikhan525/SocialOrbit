package com.socialorbit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialorbit.dto.LoginRequest;
import com.socialorbit.dto.RegisterRequest;
import com.socialorbit.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class AuthFlowTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
        userRepository.deleteAll();
    }

    @Test
    void testRegisterSuccess() throws Exception {
        RegisterRequest request = new RegisterRequest("founder@socialorbit.io", "StrongP@ssw0rd", "Orbit Founder");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token").isString())
            .andExpect(jsonPath("$.user.email").value("founder@socialorbit.io"))
            .andExpect(jsonPath("$.user.fullName").value("Orbit Founder"))
            .andExpect(jsonPath("$.user.role").value("USER"));

        assertThat(userRepository.findByEmail("founder@socialorbit.io")).isPresent();
    }

    @Test
    void testDuplicateEmailRegistrationFails() throws Exception {
        RegisterRequest request = new RegisterRequest("existing@socialorbit.io", "Secret123", "First User");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated());

        RegisterRequest duplicate = new RegisterRequest("existing@socialorbit.io", "OtherSecret", "Second User");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicate)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("An account with this email already exists"));
    }

    @Test
    void testLoginSuccess() throws Exception {
        RegisterRequest register = new RegisterRequest("login@socialorbit.io", "SecurePass123", "Login User");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)))
            .andExpect(status().isCreated());

        LoginRequest login = new LoginRequest("login@socialorbit.io", "SecurePass123");
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(login)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isString())
            .andExpect(jsonPath("$.user.email").value("login@socialorbit.io"));
    }

    @Test
    void testLoginInvalidPasswordFails() throws Exception {
        RegisterRequest register = new RegisterRequest("wrongpass@socialorbit.io", "CorrectPass", "Test User");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)))
            .andExpect(status().isCreated());

        LoginRequest login = new LoginRequest("wrongpass@socialorbit.io", "WrongPassword");
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(login)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void testMeEndpointWithJwt() throws Exception {
        RegisterRequest register = new RegisterRequest("me@socialorbit.io", "ValidPass123", "Profile User");
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)))
            .andExpect(status().isCreated())
            .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        String token = objectMapper.readTree(responseBody).get("token").asText();

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("me@socialorbit.io"))
            .andExpect(jsonPath("$.fullName").value("Profile User"));
    }

    @Test
    void testProtectedEndpointWithoutTokenFails() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void testCorsPreflightAllowedForVercelOrigin() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                .header("Origin", "https://social-orbit-zeta.vercel.app")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "Authorization,Content-Type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "https://social-orbit-zeta.vercel.app"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
            .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")))
            .andExpect(header().string("Access-Control-Allow-Headers", containsString("Authorization")));
    }

    @Test
    void testCorsActualRequestAllowedForVercelOrigin() throws Exception {
        mockMvc.perform(get("/api/health")
                .header("Origin", "https://social-orbit-zeta.vercel.app"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "https://social-orbit-zeta.vercel.app"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void testCorsRejectedForUnauthorizedOrigin() throws Exception {
        mockMvc.perform(get("/api/health")
                .header("Origin", "https://unauthorized-domain.com"))
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
