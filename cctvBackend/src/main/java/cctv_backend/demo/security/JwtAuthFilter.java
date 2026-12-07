package cctv_backend.demo.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Two ways to authenticate:
 *  - Users:      "Authorization: Bearer <jwt>"  (or ?token=<jwt> for <img> tags)  -> ROLE_USER, principal = user id (Long)
 *  - AI service: "X-API-Key: <shared key>"                                         -> ROLE_SERVICE
 * NOTE: this class is NOT a @Component on purpose - it is created inside SecurityConfig so that
 * it only runs inside the Spring Security filter chain.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final byte[] apiKey;

    public JwtAuthFilter(JwtUtil jwtUtil, String apiKey) {
        this.jwtUtil = jwtUtil;
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String key = request.getHeader("X-API-Key");
        if (key != null && MessageDigest.isEqual(key.getBytes(StandardCharsets.UTF_8), apiKey)) {
            authenticate("ai-service", "ROLE_SERVICE");
        } else {
            String token = extractToken(request);
            if (token != null) {
                Long userId = jwtUtil.verifyAndGetUserId(token);
                if (userId != null) {
                    authenticate(userId, "ROLE_USER");
                }
            }
        }
        chain.doFilter(request, response);
    }

    private static String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return request.getParameter("token");
    }

    private static void authenticate(Object principal, String role) {
        var auth = new UsernamePasswordAuthenticationToken(principal, null, List.of(new SimpleGrantedAuthority(role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
