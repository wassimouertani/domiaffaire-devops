package com.domiaffaire.api.config;

import com.domiaffaire.api.services.jwt.UserService;
import com.domiaffaire.api.utils.JwtUtil;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtUtil jwtUtil;
    private final UserService userService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        final String authHeader = request.getHeader("Authorization");
        if(StringUtils.startsWith(authHeader, "Bearer ")){
            authentifier(request, authHeader.substring(7));
        }
        filterChain.doFilter(request, response);
    }

    /**
     * Jeton invalide (mal signé, expiré, illisible) ou compte supprimé : la requête continue sans authentification et
     * Spring Security la refuse (403) si la route est protégée. Le journal garde le motif, jamais le jeton.
     */
    private void authentifier(HttpServletRequest request, String jwt) {
        try {
            String userEmail = jwtUtil.extractUserName(jwt);
            if(StringUtils.isNotEmpty(userEmail)
                    && SecurityContextHolder.getContext().getAuthentication()==null){
                UserDetails userDetails = userService.userDetailsService().loadUserByUsername(userEmail);
                if(jwtUtil.isTokenValid(jwt,userDetails)){
                    SecurityContext context = SecurityContextHolder.createEmptyContext();
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities());
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    context.setAuthentication(authToken);
                    SecurityContextHolder.setContext(context);
                }
            }
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
            log.warn("Jeton JWT refusé : {}", e.getClass().getSimpleName());
        }
    }
}
