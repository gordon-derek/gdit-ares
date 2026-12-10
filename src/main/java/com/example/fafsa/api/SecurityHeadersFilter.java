package com.example.fafsa.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Response headers for a JSON API that carries applicant data. They are set before the request is
 * handled, so error responses get them too.
 *
 * <ul>
 *   <li>{@code Strict-Transport-Security}: only on requests that arrived over HTTPS (directly, or
 *       via a trusted proxy's {@code X-Forwarded-Proto}), as RFC 6797 requires. Tells browsers and
 *       well-behaved clients never to use plain HTTP for this host.
 *   <li>{@code Cache-Control: no-store}: responses describe a person's application; no shared or
 *       browser cache should keep them.
 *   <li>{@code X-Content-Type-Options: nosniff}, a deny-all {@code Content-Security-Policy} and
 *       {@code Referrer-Policy: no-referrer}: responses are data, never a page to render, frame or
 *       navigate from.
 * </ul>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class SecurityHeadersFilter extends OncePerRequestFilter {

  static final String HSTS = "max-age=31536000; includeSubDomains";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (request.isSecure()) {
      response.setHeader("Strict-Transport-Security", HSTS);
    }
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("X-Content-Type-Options", "nosniff");
    response.setHeader("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'");
    response.setHeader("Referrer-Policy", "no-referrer");
    chain.doFilter(request, response);
  }
}
