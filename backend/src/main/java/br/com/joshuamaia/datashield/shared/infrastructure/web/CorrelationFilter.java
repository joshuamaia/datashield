package br.com.joshuamaia.datashield.shared.infrastructure.web;

import br.com.joshuamaia.datashield.shared.application.CorrelationContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorrelationFilter extends OncePerRequestFilter implements CorrelationContext {

    static final String HEADER = "X-Correlation-ID";
    private static final String KEY = "correlationId";
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9\\-]{8,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String received = request.getHeader(HEADER);
        // An unexpected value is replaced instead of logged, which also prevents log forging.
        String id = received != null && VALID.matcher(received).matches() ? received : UUID.randomUUID().toString();
        MDC.put(KEY, id);
        response.setHeader(HEADER, id);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(KEY);
        }
    }

    @Override public String current() { return MDC.get(KEY); }
}
