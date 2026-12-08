package co.domiflow.api.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authenticates "Authorization: Bearer" requests. Invalid tokens fall through as anonymous (then 401). */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
  private static final String PREFIX = "Bearer ";
  private static final int MAX_TOKEN_LENGTH = 4096;

  private final JwtService jwt;
  private final ActiveUserLookup users;

  public JwtAuthFilter(JwtService jwt, ActiveUserLookup users) {
    this.jwt = jwt;
    this.users = users;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader("Authorization");
    if (header != null && header.startsWith(PREFIX) && header.length() <= MAX_TOKEN_LENGTH) {
      try {
        UserPrincipal tokenUser = jwt.parse(header.substring(PREFIX.length()).trim());
        Optional<String> role = users.activeRole(tokenUser.id());
        if (role.isPresent()) {
          UserPrincipal user = new UserPrincipal(tokenUser.id(), role.get());
          var auth = new UsernamePasswordAuthenticationToken(user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
          SecurityContextHolder.getContext().setAuthentication(auth);
        } else {
          SecurityContextHolder.clearContext();
        }
      } catch (JwtException | IllegalArgumentException ignored) {
        SecurityContextHolder.clearContext();
      }
    }
    chain.doFilter(request, response);
  }
}
