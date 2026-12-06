package com.cosmocats.marketplace.security;

import com.cosmocats.marketplace.domain.Product;
import com.cosmocats.marketplace.service.ProductService;
import com.cosmocats.marketplace.web.ProductController;
import com.cosmocats.marketplace.web.mapper.ProductMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({ProductMapper.class, SecurityConfig.class})
@TestPropertySource(properties = "cosmocats.security.api-keys=test-key-1, test-key-2")
class SecurityChainTest {

    private static final String PRODUCT_URL = "/api/products/1";
    private static final String ERROR_BASE = "https://cosmo-cats.market/errors/";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void stubService() {
        when(productService.findById(1L))
                .thenReturn(new Product(1L, "Star Mug", "A mug", new BigDecimal("5.00"), 1L, 10));
    }

    @Test
    void requestWithoutCredentialsIsRejectedWith401ProblemJson() throws Exception {
        mockMvc.perform(get(PRODUCT_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.type").value(ERROR_BASE + "unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value(PRODUCT_URL));

        verify(productService, never()).findById(anyLong());
    }

    @Test
    void invalidBearerTokenIsRejectedWith401WithoutLeakingTheReason() throws Exception {
        when(jwtDecoder.decode("broken")).thenThrow(new BadJwtException("signature check failed"));

        mockMvc.perform(get(PRODUCT_URL).header(HttpHeaders.AUTHORIZATION, "Bearer broken"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value(ERROR_BASE + "unauthorized"))
                .andExpect(content().string(not(containsString("signature check failed"))));
    }

    @Test
    void validBearerTokenIsAccepted() throws Exception {
        Jwt token = Jwt.withTokenValue("good-token")
                .header("alg", "RS256")
                .subject("admin-cat")
                .claim("roles", List.of("ADMIN"))
                .build();
        when(jwtDecoder.decode("good-token")).thenReturn(token);

        mockMvc.perform(delete(PRODUCT_URL).header(HttpHeaders.AUTHORIZATION, "Bearer good-token"))
                .andExpect(status().isNoContent());

        verify(productService).delete(1L);
    }

    @Test
    void mockedJwtAuthenticatesTheRequest() throws Exception {
        mockMvc.perform(get(PRODUCT_URL).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Star Mug"));
    }

    @Test
    void validApiKeyIsAccepted() throws Exception {
        mockMvc.perform(get(PRODUCT_URL).header(ApiKeyAuthenticationFilter.API_KEY_HEADER, "test-key-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void invalidApiKeyIsRejectedWith401ProblemJson() throws Exception {
        mockMvc.perform(get(PRODUCT_URL).header(ApiKeyAuthenticationFilter.API_KEY_HEADER, "wrong-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(ERROR_BASE + "unauthorized"));

        verify(productService, never()).findById(anyLong());
    }

    @Test
    void blankApiKeyIsRejectedWith401() throws Exception {
        mockMvc.perform(get(PRODUCT_URL).header(ApiKeyAuthenticationFilter.API_KEY_HEADER, ""))
                .andExpect(status().isUnauthorized());
    }
}