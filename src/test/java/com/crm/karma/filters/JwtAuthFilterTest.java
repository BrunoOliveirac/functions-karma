package com.crm.karma.filters;

import com.crm.karma.enums.UserType;
import com.crm.karma.services.JwtService;
import com.crm.karma.services.TokenBlacklistService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

  @Mock
  private JwtService jwtService;

  @Mock
  private TokenBlacklistService tokenBlacklistService;

  @InjectMocks
  private JwtAuthFilter filter;

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void parsesClaimsExactlyOnceAndSetsAuthentication() throws Exception {
    Claims claims = mock(Claims.class);
    when(jwtService.parseClaims("access-jwt")).thenReturn(claims);
    when(tokenBlacklistService.isRevoked("access-jwt")).thenReturn(false);
    when(jwtService.extractEmail(claims)).thenReturn("user@email.com");
    when(jwtService.extractRoles(claims)).thenReturn(List.of(UserType.USER));

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Bearer access-jwt");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    verify(jwtService, times(1)).parseClaims("access-jwt");
    verify(chain, times(1)).doFilter(request, response);

    var auth = SecurityContextHolder.getContext().getAuthentication();
    assertNotNull(auth);
    assertEquals("user@email.com", auth.getPrincipal());
    assertEquals("ROLE_USER", auth.getAuthorities().iterator().next().getAuthority());
  }

  @Test
  void skipsAuthenticationWhenTokenIsRevoked() throws Exception {
    Claims claims = mock(Claims.class);
    when(jwtService.parseClaims("revoked-jwt")).thenReturn(claims);
    when(tokenBlacklistService.isRevoked("revoked-jwt")).thenReturn(true);

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Bearer revoked-jwt");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    verify(jwtService, times(1)).parseClaims("revoked-jwt");
    assertNull(SecurityContextHolder.getContext().getAuthentication());
  }
}

