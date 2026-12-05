package com.example.demo.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window, per-client-IP rate limiting for sensitive endpoints.
 * The client IP is request.getRemoteAddr(): in production Tomcat's RemoteIpValve
 * (server.forward-headers-strategy=native) resolves it from X-Forwarded-For set by
 * the trusted proxy, so clients cannot spoof it by sending the header themselves.
 * Note: limits are per instance; use a shared store (e.g. Redis) if you scale out.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitingFilter implements Filter {

    private static final long WINDOW_MS = 60_000;

    private record Rule(String group, int limit) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    private static final class Window {
        final long start;
        final AtomicInteger count = new AtomicInteger();
        Window(long start) { this.start = start; }
    }

    private static Rule ruleFor(String method, String path) {
        if (!"POST".equals(method) && !"PUT".equals(method)) return null;
        if (path.equals("/api/payments/webhook")) return null; // Razorpay retries must never be throttled
        if (path.endsWith("/login")) return new Rule("login", 10);
        if (path.endsWith("/register")) return new Rule("register", 5);
        if (path.startsWith("/api/auth/")) return new Rule("auth", 5);
        if (path.equals("/api/contact")) return new Rule("contact", 3);
        if (path.startsWith("/api/payments/")) return new Rule("payments", 20);
        if (path.startsWith("/api/files/upload")) return new Rule("upload", 10);
        if (path.contains("/sessions/book/")) return new Rule("college-book", 10);
        return null;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        Rule rule = ruleFor(req.getMethod(), req.getRequestURI());
        if (rule != null) {
            long now = System.currentTimeMillis();
            String key = rule.group() + ":" + req.getRemoteAddr();
            Window w = windows.compute(key, (k, old) ->
                    old == null || now - old.start >= WINDOW_MS ? new Window(now) : old);
            if (w.count.incrementAndGet() > rule.limit()) {
                HttpServletResponse res = (HttpServletResponse) response;
                long retry = Math.max(1, (WINDOW_MS - (now - w.start)) / 1000);
                res.setStatus(429);
                res.setHeader("Retry-After", String.valueOf(retry));
                res.setContentType("application/json");
                res.getWriter().write("{\"error\":\"Too many requests. Please try again in " + retry + " seconds.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    @Scheduled(fixedRate = 300_000)
    public void evictExpired() {
        long now = System.currentTimeMillis();
        windows.entrySet().removeIf(e -> now - e.getValue().start >= WINDOW_MS);
    }

    /** For tests. */
    public void reset() { windows.clear(); }
}
