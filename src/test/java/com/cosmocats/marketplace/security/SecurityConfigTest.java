package com.cosmocats.marketplace.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTest {

    @Test
    void rolesClaimIsMappedToRoleAuthorities() {
        Jwt jwt = Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .subject("cat")
                .claim("roles", List.of("ADMIN", "USER"))
                .build();

        var authentication = SecurityConfig.jwtAuthenticationConverter().convert(jwt);

        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_USER");
    }

    @Test
    void tokenWithoutRolesClaimGetsNoAuthorities() {
        Jwt jwt = Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .subject("cat")
                .build();

        var authentication = SecurityConfig.jwtAuthenticationConverter().convert(jwt);

        assertThat(authentication.getAuthorities()).isEmpty();
    }

    @Test
    void apiKeysAreSplitAndTrimmedAndBlanksDropped() {
        assertThat(SecurityConfig.parseApiKeys(" a , b ,, ")).containsExactly("a", "b");
    }
}