package com.engcoach.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P8.3, authentication. Risk K3 (a learner keeps using, or is wrongly locked out by, an expired session): test N2.
 *
 * Expected result: ADR-003 and the app README say an expired token returns 401 and the learner logs in again.
 * software-architecture.md section 5 says the error body is RFC 9457. JwtServiceTest already proves the parser
 * rejects an expired token; this class proves the same token is rejected at a real route, with the full body.
 *
 * The token is built for a real registered user, signed with the real test key, and differs from a valid one
 * only in its expiry, so the 401 can only come from the expiry. No test sleeps.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExpiredTokenRouteTest {

    private static final String SECURED_ROUTE = "/attempts";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Value("${engcoach.jwt.secret}") private String jwtSecret;

    private String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    // Reads the "sub" claim of a token we just received, without verifying it (the payload is plain base64url).
    private String subjectOf(String token) throws Exception {
        String payload = token.split("\\.")[1];
        JsonNode claims = objectMapper.readTree(Base64.getUrlDecoder().decode(payload));
        return claims.get("sub").asText();
    }

    private String tokenExpiredSince(String subject, Duration expiredFor) {
        Instant expiredAt = Instant.now().minus(expiredFor);
        return Jwts.builder()
                .subject(subject)
                .issuedAt(Date.from(expiredAt.minus(Duration.ofHours(3))))
                .expiration(Date.from(expiredAt))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Test
    void securedRoute_withValidToken_isAccepted() throws Exception {
        String token = registerAndGetToken("expiry-control@example.com");

        mockMvc.perform(get(SECURED_ROUTE).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void securedRoute_withExpiredTokenOfARealUser_returns401ProblemDetail() throws Exception {
        String subject = subjectOf(registerAndGetToken("expiry-real-user@example.com"));
        String expired = tokenExpiredSince(subject, Duration.ofMinutes(1));

        mockMvc.perform(get(SECURED_ROUTE).header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.title").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").exists());
    }
}
