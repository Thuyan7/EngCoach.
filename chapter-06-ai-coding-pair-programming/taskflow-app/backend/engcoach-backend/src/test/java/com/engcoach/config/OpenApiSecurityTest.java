package com.engcoach.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.yaml.snakeyaml.Yaml;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * P8.3, authentication. Risks K6 (cross-user access) and K13 (code and openapi.yaml drift on security requirements): test N4.
 *
 * openapi.yaml is the source of truth. An operation that declares `security: bearerAuth` must answer 401 when
 * called with no token; an operation that declares none must not be rejected by the security layer. The test
 * reads the spec, so a route added later is checked without editing the test.
 *
 * Limit: a spec path that the backend does not implement also answers 401 without a token, so this test does not
 * prove every spec path is implemented (OpenApiContractTest covers the contract shape).
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiSecurityTest {

    private static final Path SPEC = Path.of(
            "../../../../chapter-05-ai-for-software-design-architecture/design/openapi.yaml");
    private static final List<String> METHODS = List.of("get", "post", "put", "patch", "delete");

    @Autowired private MockMvc mockMvc;

    private record Operation(String method, String path, boolean secured) {
        String label() {
            return method.toUpperCase() + " " + path;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Operation> operationsFromSpec() throws Exception {
        Map<String, Object> spec;
        try (Reader reader = Files.newBufferedReader(SPEC)) {
            spec = new Yaml().load(reader);
        }
        List<Operation> operations = new ArrayList<>();
        Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
        for (Map.Entry<String, Object> pathEntry : paths.entrySet()) {
            Map<String, Object> item = (Map<String, Object>) pathEntry.getValue();
            for (String method : METHODS) {
                Object operation = item.get(method);
                if (operation == null) {
                    continue;
                }
                Object security = ((Map<String, Object>) operation).get("security");
                boolean secured = security instanceof List<?> list && !list.isEmpty();
                operations.add(new Operation(method, pathEntry.getKey(), secured));
            }
        }
        return operations;
    }

    private MvcResult callWithoutToken(Operation operation) throws Exception {
        String url = operation.path().replaceAll("\\{[^}]+}", "1");
        return mockMvc.perform(request(HttpMethod.valueOf(operation.method().toUpperCase()), url)
                .contentType("application/json").content("{}")).andReturn();
    }

    @Test
    void everyOperationThatDeclaresBearerAuth_answers401ProblemDetailWithoutAToken() throws Exception {
        List<Operation> secured = operationsFromSpec().stream().filter(Operation::secured).toList();
        assertFalse(secured.isEmpty(), "the spec should declare at least one secured operation");

        List<String> offenders = new ArrayList<>();
        for (Operation operation : secured) {
            MvcResult result = callWithoutToken(operation);
            String contentType = String.valueOf(result.getResponse().getContentType());
            if (result.getResponse().getStatus() != 401 || !contentType.startsWith("application/problem+json")) {
                offenders.add(operation.label() + " -> " + result.getResponse().getStatus() + " " + contentType);
            }
        }
        assertTrue(offenders.isEmpty(), "secured operations that did not answer 401 problem+json: " + offenders);
    }

    @Test
    void everyOperationWithoutSecurity_isNotRejectedByTheSecurityLayer() throws Exception {
        List<Operation> open = operationsFromSpec().stream().filter(op -> !op.secured()).toList();
        assertFalse(open.isEmpty(), "the spec should declare at least one public operation");

        List<String> offenders = new ArrayList<>();
        for (Operation operation : open) {
            MvcResult result = callWithoutToken(operation);
            int status = result.getResponse().getStatus();
            String body = result.getResponse().getContentAsString();
            // A login with bad credentials legitimately answers 401, so the entry point is told apart by its title.
            if (status == 403 || body.contains("Authentication required")) {
                offenders.add(operation.label() + " -> " + status);
            }
        }
        assertTrue(offenders.isEmpty(), "public operations rejected by the security layer: " + offenders);
    }
}
