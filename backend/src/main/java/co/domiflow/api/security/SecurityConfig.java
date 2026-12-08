package co.domiflow.api.security;

import co.domiflow.api.common.Roles;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {
  public static final int BCRYPT_STRENGTH = 12;

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
  }

  /** The JWT filter runs inside the security chain only, not as a second servlet filter. */
  @Bean
  FilterRegistrationBean<JwtAuthFilter> jwtFilterRegistration(JwtAuthFilter filter) {
    FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(filter);
    registration.setEnabled(false);
    return registration;
  }

  @Bean
  SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwt, JsonSecurityHandlers handlers,
      @Qualifier("corsConfigurationSource") CorsConfigurationSource cors) throws Exception {
    return http
      .csrf(csrf -> csrf.disable()) // Stateless bearer tokens; no cookies are used for auth.
      .cors(c -> c.configurationSource(cors))
      .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
      .httpBasic(b -> b.disable())
      .formLogin(f -> f.disable())
      .logout(l -> l.disable())
      .requestCache(r -> r.disable())
      .anonymous(Customizer.withDefaults())
      .exceptionHandling(e -> e.authenticationEntryPoint(handlers.unauthorized()).accessDeniedHandler(handlers.forbidden()))
      .headers(h -> h
        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000))
        .contentTypeOptions(Customizer.withDefaults())
        .frameOptions(f -> f.deny())
        .cacheControl(Customizer.withDefaults())
        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"))
        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=()"))
        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Opener-Policy", "same-origin"))
        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Resource-Policy", "same-site")))
      .authorizeHttpRequests(a -> a
        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
        .requestMatchers("/error").permitAll()
        .requestMatchers(HttpMethod.GET, "/actuator/health", "/api/categories", "/api/merchants", "/api/merchants/**", "/api/payments/provider").permitAll()
        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register", "/api/webhooks/wompi").permitAll()
        .requestMatchers("/api/admin/**").hasRole(Roles.ADMINISTRADOR)
        .requestMatchers("/api/my/**").hasRole(Roles.COMERCIO)
        .requestMatchers("/api/courier/**").hasRole(Roles.REPARTIDOR)
        .requestMatchers("/api/deliveries/**").hasAnyRole(Roles.REPARTIDOR, Roles.ADMINISTRADOR)
        .anyRequest().authenticated())
      .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class)
      .build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource(@Value("${domiflow.cors.allowed-origin}") String origins) {
    List<String> allowed = Arrays.stream(origins.split(","))
      .map(String::trim).map(o -> o.replaceAll("/+$", "")).filter(o -> !o.isEmpty()).toList();
    if (allowed.contains("*")) throw new IllegalArgumentException("FRONTEND_ORIGIN must list explicit origins, not *");
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(allowed);
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    config.setExposedHeaders(List.of("Retry-After"));
    config.setAllowCredentials(false);
    config.setMaxAge(3600L);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
