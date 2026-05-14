package br.unipar.frameworks.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final long WINDOW_DURATION_MS = 60000;
    private static final int MAX_REQUESTS = 60;

    private final Map<String, RequestCounter> requestCounters = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String clientIp = request.getRemoteAddr();
        long now = Instant.now().toEpochMilli();

        requestCounters.compute(clientIp, (ip, counter) -> {
            if (counter == null || now - counter.timestamp > WINDOW_DURATION_MS) {
                return new RequestCounter(1, now);
            }
            counter.count++;
            return counter;
        });

        RequestCounter counter = requestCounters.get(clientIp);

        if (counter.count > MAX_REQUESTS) {
            response.setStatus(429);
            response.getWriter().write("Limite de requisições excedido. Tente novamente em instantes.");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static class RequestCounter {
        int count;
        long timestamp;

        RequestCounter(int count, long timestamp) {
            this.count = count;
            this.timestamp = timestamp;
        }
    }
}
