package com.cosmocats.marketplace.security;

import com.cosmocats.marketplace.domain.Product;
import com.cosmocats.marketplace.persistence.repository.CategoryRepository;
import com.cosmocats.marketplace.persistence.repository.ProductRepository;
import com.cosmocats.marketplace.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(ProductServiceSecurityTest.TestConfig.class)
class ProductServiceSecurityTest {

    @Configuration
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        ProductRepository productRepository() {
            return Mockito.mock(ProductRepository.class);
        }

        @Bean
        CategoryRepository categoryRepository() {
            return Mockito.mock(CategoryRepository.class);
        }

        @Bean
        ProductService productService(ProductRepository productRepository, CategoryRepository categoryRepository) {
            return new ProductService(productRepository, categoryRepository);
        }
    }

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @BeforeEach
    void resetMocks() {
        Mockito.reset(productRepository, categoryRepository);
    }

    private Product input() {
        return new Product(null, "Star Mug", "A mug", new BigDecimal("5.00"), 1L, 10);
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCanRead() {
        when(productRepository.count()).thenReturn(3L);

        assertThat(productService.count()).isEqualTo(3L);
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCannotCreate() {
        assertThatThrownBy(() -> productService.create(input())).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(productRepository, categoryRepository);
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCannotUpdate() {
        assertThatThrownBy(() -> productService.update(1L, input())).isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(productRepository, categoryRepository);
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCannotDelete() {
        assertThatThrownBy(() -> productService.delete(1L)).isInstanceOf(AccessDeniedException.class);

        verify(productRepository, never()).deleteById(anyLong());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanDelete() {
        when(productRepository.existsById(1L)).thenReturn(true);

        productService.delete(1L);

        verify(productRepository).deleteById(1L);
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void userWithoutRequiredRoleCannotEvenRead() {
        assertThatThrownBy(() -> productService.count()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void anonymousCallIsRejected() {
        assertThatThrownBy(() -> productService.count()).isInstanceOf(AuthenticationException.class);
    }
}