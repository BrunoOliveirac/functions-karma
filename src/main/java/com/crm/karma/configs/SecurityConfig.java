package com.crm.karma.configs;

import com.crm.karma.filters.JwtAuthFilter;
import com.crm.karma.filters.RateLimitFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(RateLimitProperties.class)
public class SecurityConfig {

  private final List<String> allowedOrigins;
  private final boolean apiDocsEnabled;
  private final boolean swaggerUiEnabled;

  public SecurityConfig(
      @Value("${app.websocket.allowed-origins:http://localhost:3000}") List<String> allowedOrigins,
      @Value("${springdoc.api-docs.enabled:true}") boolean apiDocsEnabled,
      @Value("${springdoc.swagger-ui.enabled:true}") boolean swaggerUiEnabled
  ) {
    this.allowedOrigins = allowedOrigins;
    this.apiDocsEnabled = apiDocsEnabled;
    this.swaggerUiEnabled = swaggerUiEnabled;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      JwtAuthFilter jwtAuthFilter,
      RateLimitFilter rateLimitFilter
  ) {
    http
        .csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .sessionManagement(session ->
            session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
        )
        .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
        .addFilterAfter(rateLimitFilter, JwtAuthFilter.class)
        .authorizeHttpRequests(auth -> {
          // SSE/async timeout and error dispatches reuse the original URI
          // (/notifications/stream) without a SecurityContext: the JWT filter
          // skips async dispatches and this API is stateless. Denying them
          // leaves the async connection open and starves the browser.
          auth
              .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR)
              .permitAll()
              // /error must be public: ResponseStatusException (and other MVC errors)
              // are forwarded here; if secured, every error becomes 403 Forbidden.
              // /ws is authenticated in WebSocketAuthHandshakeInterceptor using a
              // short-lived single-use ticket issued by POST /ws/ticket.
              .requestMatchers(
                  "/error",
                  "/auth/**",
                  "/ws"
              )
              .permitAll();

          if (swaggerUiEnabled) {
            auth.requestMatchers("/swagger-ui/**").permitAll();
          }

          if (apiDocsEnabled) {
            auth.requestMatchers("/v3/api-docs/**").permitAll();
          }

          auth.anyRequest().authenticated();
        });

    return http.build();
  }

  /**
   * The filter lives in the security chain; disabling servlet auto-registration
   * prevents it from running twice per request.
   */
  @Bean
  public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(
      JwtAuthFilter jwtAuthFilter
  ) {
    FilterRegistrationBean<JwtAuthFilter> registration =
        new FilterRegistrationBean<>(jwtAuthFilter);
    registration.setEnabled(false);
    return registration;
  }

  /**
   * The filter also lives in the security chain, after the JWT filter.
   * Leaving the servlet registration on would consume two tokens per request.
   */
  @Bean
  public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(
      RateLimitFilter rateLimitFilter
  ) {
    FilterRegistrationBean<RateLimitFilter> registration =
        new FilterRegistrationBean<>(rateLimitFilter);
    registration.setEnabled(false);
    return registration;
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();

    for (String allowedOrigin : allowedOrigins) {
      configuration.addAllowedOriginPattern(allowedOrigin);
    }

    configuration.addAllowedHeader("*");
    configuration.addAllowedMethod("*");
    configuration.setAllowCredentials(true);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }
}
