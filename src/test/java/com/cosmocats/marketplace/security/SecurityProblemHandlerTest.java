package com.cosmocats.marketplace.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityProblemHandlerTest {

    private final SecurityProblemHandler handler = new SecurityProblemHandler(new ObjectMapper());

    @Test
    void accessDeniedProducesForbiddenProblemDetail() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("DELETE", "/api/products/1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("internal reason"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString())
                .contains("https://cosmo-cats.market/errors/forbidden")
                .contains("\"status\":403")
                .contains("\"instance\":\"/api/products/1\"")
                .doesNotContain("internal reason");
    }
}