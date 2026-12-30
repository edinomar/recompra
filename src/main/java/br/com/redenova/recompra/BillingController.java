package br.com.redenova.recompra;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class BillingController {
    private final BillingService billing;

    public BillingController(BillingService billing) { this.billing = billing; }

    @GetMapping("/billing/subscription")
    public BillingService.SubscriptionResponse current(@AuthenticationPrincipal AuthenticatedUser user) {
        BillingService.SubscriptionResponse current = billing.current(tenant(user));
        return current == null ? new BillingService.SubscriptionResponse("", "NONE", "", java.math.BigDecimal.ZERO,
            "", null, null, null, null, "") : current;
    }

    @GetMapping("/billing/payments")
    public List<BillingService.PaymentResponse> payments(@AuthenticationPrincipal AuthenticatedUser user) {
        return billing.paymentHistory(tenant(user));
    }

    @PostMapping("/billing/confirm-payment")
    public ResponseEntity<Void> confirmPayment(@AuthenticationPrincipal AuthenticatedUser user,
                                                @RequestParam("paymentId") String paymentId) {
        billing.confirmReturnedPayment(tenant(user), paymentId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/billing/subscription")
    public BillingService.CheckoutResponse start(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @Valid @RequestBody BillingService.CheckoutRequest request) {
        return billing.startSubscription(tenant(user), request);
    }

    @PostMapping("/billing/subscription/cancel")
    public ResponseEntity<Void> cancel(@AuthenticationPrincipal AuthenticatedUser user) {
        billing.cancel(tenant(user));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/billing/mock-payment")
    public ResponseEntity<Void> simulatePayment(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @Valid @RequestBody MockPaymentRequest request) {
        billing.simulatePayment(tenant(user), request.subscriptionId(), request.approved());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/webhooks/mercadopago")
    public void webhook(@RequestHeader(value = "x-signature", required = false) String signature,
                        @RequestHeader(value = "x-request-id", required = false) String requestId,
                        @RequestParam(value = "data.id", required = false) String dataId,
                        @RequestBody JsonNode payload) {
        billing.acceptWebhook(signature, requestId, dataId, payload);
    }

    private String tenant(AuthenticatedUser user) {
        if (user == null || user.pharmacyId() == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Conta sem estabelecimento associado");
        return user.pharmacyId();
    }

    public record MockPaymentRequest(@jakarta.validation.constraints.NotBlank String subscriptionId, boolean approved) {}
}
