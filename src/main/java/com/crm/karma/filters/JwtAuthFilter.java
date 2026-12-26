package com.crm.karma.filters;

import com.crm.karma.services.JwtService;
import com.crm.karma.services.TokenBlacklistService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Authenticates requests carrying a Bearer access token by parsing JWT claims
 * exactly once per request and verifying that the token is not blacklisted.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

  private final JwtService jwtService;
  private final TokenBlacklistService tokenBlacklistService;

  public JwtAuthFilter(JwtService jwtService, TokenBlacklistService tokenBlacklistService) {
    this.jwtService = jwtService;
    this.tokenBlacklistService = tokenBlacklistService;
  }

  @Override
  protected void doFilterInternal(
    HttpServletRequest request,
    @NonNull HttpServletResponse response,
    @NonNull FilterChain filterChain
  ) throws ServletException, IOException {
    String authHeader = request.getHeader("Authorization");

    if (authHeader != null && authHeader.startsWith("Bearer ")) {
      authenticate(request, authHeader.substring(7));
    }

    filterChain.doFilter(request, response);
  }

  private void authenticate(HttpServletRequest request, String token) {
    try {
      if (SecurityContextHolder.getContext().getAuthentication() != null) {
        return;
      }

      Claims claims = jwtService.parseClaims(token);

      if (tokenBlacklistService.isRevoked(token)) {
        return;
      }

      String email = jwtService.extractEmail(claims);
      var roles = jwtService.extractRoles(claims);

      var authorities = roles.stream()
        .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
        .toList();

      UsernamePasswordAuthenticationToken auth =
        new UsernamePasswordAuthenticationToken(
          email,
          null,
          authorities
        );

      auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
      SecurityContextHolder.getContext().setAuthentication(auth);
    } catch (Exception ignored) {
      // Invalid or expired JWT — leave SecurityContext unauthenticated.
    }
  }
}
