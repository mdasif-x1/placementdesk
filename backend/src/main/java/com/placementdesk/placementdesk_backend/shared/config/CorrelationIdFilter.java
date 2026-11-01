package com.placementdesk.placementdesk_backend.shared.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filter that establishes and propagates correlation IDs across request boundaries (T44).
 * Enriches MDC logging with correlation ID and authenticated user context without logging sensitive credentials.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    public static final String MDC_CORRELATION_ID_KEY = "correlationId";
    public static final String MDC_USER_EMAIL_KEY = "userEmail";

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String correlationId = request.getHeader(CORRELATION_ID_HEADER);
        if (correlationId == null || correlationId.trim().isEmpty()) {
            correlationId = UUID.randomUUID().toString();
        } else {
            correlationId = correlationId.trim();
        }

        MDC.put(MDC_CORRELATION_ID_KEY, correlationId);
        response.setHeader(CORRELATION_ID_HEADER, correlationId);

        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
                MDC.put(MDC_USER_EMAIL_KEY, auth.getName());
            }

            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_USER_EMAIL_KEY);
            MDC.remove(MDC_CORRELATION_ID_KEY);
        }
    }

    /**
     * Resolves the current request's correlation ID from MDC or returns a fresh random UUID if running
     * in a background thread or scheduled job context.
     */
    public static String getCurrentCorrelationId() {
        String id = MDC.get(MDC_CORRELATION_ID_KEY);
        return (id != null && !id.isBlank()) ? id : UUID.randomUUID().toString();
    }
}
