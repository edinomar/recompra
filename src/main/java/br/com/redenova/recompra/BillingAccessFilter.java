package br.com.redenova.recompra;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class BillingAccessFilter extends OncePerRequestFilter {
    private final BillingSubscriptionRepository subscriptions;
    private final boolean allowUnsubscribed;
    private final int graceDays;

    public BillingAccessFilter(BillingSubscriptionRepository subscriptions,
                               @Value("${recompra.billing.allow-unsubscribed:true}") boolean allowUnsubscribed,
                               @Value("${recompra.billing.grace-days:7}") int graceDays) {
        this.subscriptions = subscriptions;
        this.allowUnsubscribed = allowUnsubscribed;
        this.graceDays = Math.max(0, graceDays);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/") || path.startsWith("/api/auth/")
            || path.startsWith("/api/billing/") || path.startsWith("/api/webhooks/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)
            || user.pharmacyId() == null || "SYSTEM_ADMIN".equals(user.role())) {
            chain.doFilter(request, response);
            return;
        }
        BillingSubscription subscription = subscriptions.findFirstByPharmacyIdOrderByCreatedAtDesc(user.pharmacyId()).orElse(null);
        if (subscription == null) {
            if (allowUnsubscribed) chain.doFilter(request, response);
            else reject(response, "Este estabelecimento precisa contratar um plano para continuar.");
            return;
        }
        Instant now = Instant.now();
        boolean allowed = "ACTIVE".equals(subscription.status) || "TRIAL".equals(subscription.status);
        if ("OVERDUE".equals(subscription.status) && subscription.updatedAt != null) {
            allowed = now.isBefore(subscription.updatedAt.plusSeconds(graceDays * 86400L));
        }
        if ("CANCELED".equals(subscription.status)) {
            Instant paidThrough = subscription.currentPeriodEndsAt != null ? subscription.currentPeriodEndsAt : subscription.trialEndsAt;
            allowed = paidThrough != null && paidThrough.isAfter(now);
        }
        if (allowed) chain.doFilter(request, response);
        else reject(response, "O acesso está suspenso pela situação da assinatura.");
    }

    private void reject(HttpServletResponse response, String message) throws IOException {
        response.setStatus(402);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
