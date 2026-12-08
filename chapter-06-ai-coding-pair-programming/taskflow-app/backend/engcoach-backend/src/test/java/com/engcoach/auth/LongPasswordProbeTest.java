package com.engcoach.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** THROWAWAY probe for E6, never merged: records what the app does with passwords longer than 72 bytes. */
@SpringBootTest
@AutoConfigureMockMvc
class LongPasswordProbeTest {

    @Autowired private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private String call(String path, String email, String password) {
        try {
            var result = mockMvc.perform(post(path).contentType("application/json")
                    .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password)))).andReturn();
            String body = result.getResponse().getContentAsString();
            return result.getResponse().getStatus() + " " + result.getResponse().getContentType() + " "
                    + (body.length() > 140 ? body.substring(0, 140) : body);
        } catch (Throwable t) {
            return "THREW " + t.getClass().getName() + ": " + t.getMessage();
        }
    }

    @Test
    void probe() {
        String a72 = "a".repeat(72);
        String long100 = a72 + "b".repeat(28);          // 100 chars, 100 bytes
        String sameStartOtherTail = a72 + "c".repeat(28); // same first 72 bytes, different tail
        System.out.println("E6-PROBE register 100 chars: " + call("/auth/register", "probe100@example.com", long100));
        System.out.println("E6-PROBE login same 100 chars: " + call("/auth/login", "probe100@example.com", long100));
        System.out.println("E6-PROBE login first 72 chars only: " + call("/auth/login", "probe100@example.com", a72));
        System.out.println("E6-PROBE login other tail after 72: " + call("/auth/login", "probe100@example.com", sameStartOtherTail));
        System.out.println("E6-PROBE login wrong password: " + call("/auth/login", "probe100@example.com", "totally-different-pw"));

        String e40 = "é".repeat(40);   // 40 chars, 80 bytes in UTF-8
        String e36 = "é".repeat(36);   // 72 bytes
        System.out.println("E6-PROBE register 40 x e-acute (80 bytes): " + call("/auth/register", "probeaccent@example.com", e40));
        System.out.println("E6-PROBE login 36 x e-acute (72 bytes): " + call("/auth/login", "probeaccent@example.com", e36));

        System.out.println("E6-PROBE register 10000 chars: " + call("/auth/register", "probe10k@example.com", "x".repeat(10_000)));
        System.out.println("E6-PROBE register 72 chars exactly: " + call("/auth/register", "probe72@example.com", a72));
    }
}
