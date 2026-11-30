package com.engcoach.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding L1: the raw password reset token is written to the log only when
 * engcoach.auth.log-reset-token is true, and only the dev profile turns it on.
 * Outside dev (the default) the token must never reach the log.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ResetTokenLogTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private void send(String path, Map<String, String> body, int expectedStatus) throws Exception {
        mockMvc.perform(post(path).contentType("application/json").content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void forgotPassword_byDefault_doesNotWriteTheRawTokenToTheLog(CapturedOutput output) throws Exception {
        send("/auth/register", Map.of("email", "l1-nolog@example.com", "password", "correct-horse-battery"), 201);

        send("/auth/forgot-password", Map.of("email", "l1-nolog@example.com"), 200);

        assertThat(output.getAll()).doesNotContain("reset token = ");
    }

    // Invariant: the token is still created and stored (as a hash) and the response is the same 200.
    @Test
    void forgotPassword_byDefault_stillStoresTheTokenAndReturns200() throws Exception {
        send("/auth/register", Map.of("email", "l1-stored@example.com", "password", "correct-horse-battery"), 201);
        long before = passwordResetTokenRepository.count();

        send("/auth/forgot-password", Map.of("email", "l1-stored@example.com"), 200);

        assertThat(passwordResetTokenRepository.count()).isEqualTo(before + 1);
    }

    @Test
    void theDevProfileTurnsTokenLoggingOn() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-dev.yml"));
        Properties dev = yaml.getObject();

        assertThat(dev.getProperty("engcoach.auth.log-reset-token")).isEqualTo("true");
    }
}
