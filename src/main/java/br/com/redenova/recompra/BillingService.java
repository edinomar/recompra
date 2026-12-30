package br.com.redenova.recompra;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BillingService {
    private static final Logger log = LoggerFactory.getLogger(BillingService.class);
    private static final List<String> CURRENT_STATUSES = List.of("PENDING", "TRIAL", "ACTIVE", "OVERDUE", "SUSPENDED");
    private final BillingPlanRepository plans;
    private final BillingSubscriptionRepository subscriptions;
    private final BillingPaymentRepository payments;
    private final BillingWebhookEventRepository events;
    private final BillingSubscriptionHistoryRepository history;
    private final MercadoPagoClient mercadoPago;
    private final MercadoPagoWebhookVerifier verifier;
    private final String appBaseUrl;
    private final String billingProvider;

    public BillingService(BillingPlanRepository plans, BillingSubscriptionRepository subscriptions,
                          BillingPaymentRepository payments, BillingWebhookEventRepository events,
                          BillingSubscriptionHistoryRepository history,
                          MercadoPagoClient mercadoPago, MercadoPagoWebhookVerifier verifier,
                          @Value("${recompra.app-base-url:http://localhost:8080}") String appBaseUrl,
                          @Value("${recompra.billing.provider:mercadopago}") String billingProvider) {
        this.plans = plans;
        this.subscriptions = subscriptions;
        this.payments = payments;
        this.events = events;
        this.history = history;
        this.mercadoPago = mercadoPago;
        this.verifier = verifier;
        this.appBaseUrl = appBaseUrl.replaceAll("/$", "");
        this.billingProvider = billingProvider;
    }

    @Transactional
    public CheckoutResponse startSubscription(String pharmacyId, CheckoutRequest request) {
        if (subscriptions.findFirstByPharmacyIdAndStatusInOrderByCreatedAtDesc(pharmacyId, CURRENT_STATUSES).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este estabelecimento já possui uma assinatura em andamento");
        }
        BillingPlan plan = plans.findById(request.planId())
            .filter(p -> p.active).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plano não encontrado ou inativo"));
        BigDecimal amount;
        int frequency;
        if ("MONTHLY".equals(request.billingPeriod())) {
            amount = plan.monthlyPrice;
            frequency = 1;
        } else if ("ANNUAL".equals(request.billingPeriod()) && plan.annualPrice != null) {
            amount = plan.annualPrice;
            frequency = 12;
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Período de cobrança inválido para este plano");
        }

        BillingSubscription subscription = new BillingSubscription();
        subscription.id = UUID.randomUUID().toString();
        subscription.pharmacyId = pharmacyId;
        subscription.planId = plan.id;
        subscription.billingPeriod = request.billingPeriod();
        subscription.status = "PENDING";
        subscription.payerEmail = request.payerEmail().trim().toLowerCase();
        subscription.externalReference = subscription.id;
        subscription.amount = amount;
        // The id is assigned above, so Spring Data may persist this entity through
        // merge. Keep the managed instance returned by saveAndFlush: @PrePersist
        // initializes createdAt on that instance, not necessarily on this object.
        subscription = subscriptions.saveAndFlush(subscription);
        recordStatus(subscription, null, "PENDING", "Checkout de assinatura iniciado");
        log.info("Checkout recorrente iniciado. pharmacyId={} subscriptionId={} planId={} billingPeriod={}",
            pharmacyId, subscription.id, plan.id, subscription.billingPeriod);

        if ("mock".equalsIgnoreCase(billingProvider)) {
            subscription.checkoutUrl = appBaseUrl + "/billing-simulacao.html?subscriptionId=" + subscription.id;
            subscriptions.save(subscription);
            log.info("Checkout local simulado criado. pharmacyId={} subscriptionId={} planId={}",
                pharmacyId, subscription.id, plan.id);
            return new CheckoutResponse(subscription.id, subscription.status, subscription.checkoutUrl);
        }

        Map<String, Object> recurring = new HashMap<>();
        recurring.put("frequency", frequency);
        recurring.put("frequency_type", "months");
        recurring.put("transaction_amount", amount);
        recurring.put("currency_id", "BRL");
        if (plan.trialDays > 0) recurring.put("free_trial", Map.of("frequency", plan.trialDays, "frequency_type", "days"));
        Map<String, Object> payload = Map.of(
            "reason", ("Recompra - " + plan.name).substring(0, Math.min(60, ("Recompra - " + plan.name).length())),
            "external_reference", subscription.externalReference,
            "payer_email", subscription.payerEmail,
            "back_url", appBaseUrl + "/?billing=return",
            "auto_recurring", recurring,
            "status", "pending"
        );
        try {
            JsonNode remote = mercadoPago.createSubscription(payload, subscription.id);
            subscription.providerSubscriptionId = text(remote, "id");
            subscription.checkoutUrl = text(remote, "init_point");
            subscriptions.save(subscription);
            if (subscription.providerSubscriptionId == null || subscription.checkoutUrl == null) {
                throw new IllegalStateException("Mercado Pago não retornou o identificador ou a URL do checkout");
            }
            log.info("Checkout recorrente criado no provedor. subscriptionId={} providerSubscriptionId={}",
                subscription.id, subscription.providerSubscriptionId);
            return new CheckoutResponse(subscription.id, subscription.status, subscription.checkoutUrl);
        } catch (RuntimeException exception) {
            log.warn("Falha ao criar checkout recorrente. subscriptionId={} errorType={} reason={}",
                subscription.id, exception.getClass().getSimpleName(), exception.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Não foi possível iniciar o checkout no Mercado Pago");
        }
    }

    @Transactional
    public SubscriptionResponse current(String pharmacyId) {
        BillingSubscription latest = subscriptions.findFirstByPharmacyIdOrderByCreatedAtDesc(pharmacyId).orElse(null);
        // Webhooks can be delayed or missed. Reconcile a pending checkout with Mercado Pago
        // when the account page is opened so its displayed status does not depend on delivery.
        if (!"mock".equalsIgnoreCase(billingProvider) && latest != null && "PENDING".equals(latest.status) && latest.providerSubscriptionId != null) {
            try {
                updateSubscription(mercadoPago.getSubscription(latest.providerSubscriptionId));
            } catch (RuntimeException exception) {
                log.warn("N\u00e3o foi poss\u00edvel sincronizar assinatura pendente. subscriptionId={} errorType={}",
                    latest.id, exception.getClass().getSimpleName());
            }
        }
        return subscriptions.findFirstByPharmacyIdOrderByCreatedAtDesc(pharmacyId)
            .map(s -> new SubscriptionResponse(s.id, s.status, s.billingPeriod, s.amount, s.payerEmail,
                s.nextPaymentAt, s.trialEndsAt, s.currentPeriodEndsAt, s.checkoutUrl,
                plans.findById(s.planId).map(p -> p.name).orElse("Plano")))
            .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> paymentHistory(String pharmacyId) {
        return subscriptions.findFirstByPharmacyIdOrderByCreatedAtDesc(pharmacyId)
            .map(s -> payments.findAllBySubscriptionIdOrderByCreatedAtDesc(s.id).stream()
                .map(p -> new PaymentResponse(p.id, p.status, p.amount, p.feeAmount, p.netAmount, p.approvedAt, p.providerStatus)).toList())
            .orElse(List.of());
    }

    @Transactional
    public void confirmReturnedPayment(String pharmacyId, String paymentId) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pagamento inv\u00e1lido");
        }
        JsonNode payment = mercadoPago.getPayment(paymentId);
        String reference = text(payment, "external_reference");
        String normalizedReference = reference != null && reference.matches("(?i)[0-9a-f]{32}")
            ? reference.substring(0, 8) + "-" + reference.substring(8, 12) + "-"
                + reference.substring(12, 16) + "-" + reference.substring(16, 20) + "-" + reference.substring(20)
            : reference;
        BillingSubscription subscription = subscriptions.findByExternalReference(reference)
            .or(() -> subscriptions.findById(normalizedReference))
            .filter(candidate -> pharmacyId.equals(candidate.pharmacyId))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assinatura do pagamento n\u00e3o encontrada"));
        updatePayment(payment, subscription.providerSubscriptionId);
    }

    @Transactional
    public void cancel(String pharmacyId) {
        BillingSubscription subscription = subscriptions.findFirstByPharmacyIdAndStatusInOrderByCreatedAtDesc(pharmacyId, CURRENT_STATUSES)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assinatura não encontrada"));
        if (subscription.providerSubscriptionId == null) {
            String oldStatus = subscription.status;
            subscription.status = "CANCELED";
            subscription.canceledAt = Instant.now();
            recordStatus(subscription, oldStatus, subscription.status, "Cancelamento solicitado pelo estabelecimento");
            log.info("Assinatura cancelada localmente. pharmacyId={} subscriptionId={}", pharmacyId, subscription.id);
            return;
        }
        JsonNode remote = mercadoPago.cancelSubscription(subscription.providerSubscriptionId);
        if ("cancelled".equalsIgnoreCase(text(remote, "status"))) {
            String oldStatus = subscription.status;
            subscription.status = "CANCELED";
            subscription.canceledAt = Instant.now();
            recordStatus(subscription, oldStatus, subscription.status, "Cancelamento confirmado pelo Mercado Pago");
            log.info("Assinatura cancelada no provedor. pharmacyId={} subscriptionId={} providerSubscriptionId={}",
                pharmacyId, subscription.id, subscription.providerSubscriptionId);
        }
    }

    @Transactional
    public void simulatePayment(String pharmacyId, String subscriptionId, boolean approved) {
        if (!"mock".equalsIgnoreCase(billingProvider)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Simulacao de pagamento indisponivel");
        }
        BillingSubscription subscription = subscriptions.findById(subscriptionId)
            .filter(candidate -> pharmacyId.equals(candidate.pharmacyId))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assinatura nao encontrada"));
        if (!"PENDING".equals(subscription.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta assinatura nao aguarda pagamento");
        }
        String oldStatus = subscription.status;
        Instant now = Instant.now();
        BillingPayment payment = new BillingPayment();
        payment.subscriptionId = subscription.id;
        payment.providerPaymentId = "mock_" + UUID.randomUUID();
        payment.providerStatus = approved ? "approved" : "rejected";
        payment.status = approved ? "APPROVED" : "REJECTED";
        payment.amount = subscription.amount;
        payment.feeAmount = BigDecimal.ZERO;
        payment.netAmount = approved ? subscription.amount : BigDecimal.ZERO;
        payment.approvedAt = approved ? now : null;
        payments.save(payment);
        if (approved) {
            boolean hasTrial = plans.findById(subscription.planId).map(plan -> plan.trialDays > 0).orElse(false);
            if (hasTrial) {
                subscription.status = "TRIAL";
                subscription.trialEndsAt = now.plusSeconds(plans.findById(subscription.planId).orElseThrow().trialDays * 86400L);
                subscription.nextPaymentAt = subscription.trialEndsAt;
            } else {
                subscription.status = "ACTIVE";
                subscription.currentPeriodEndsAt = "ANNUAL".equals(subscription.billingPeriod)
                    ? now.atZone(java.time.ZoneOffset.UTC).plusYears(1).toInstant()
                    : now.atZone(java.time.ZoneOffset.UTC).plusMonths(1).toInstant();
                subscription.nextPaymentAt = subscription.currentPeriodEndsAt;
            }
        } else {
            subscription.status = "OVERDUE";
        }
        recordStatus(subscription, oldStatus, subscription.status,
            approved ? "Pagamento aprovado na simulacao local" : "Pagamento recusado na simulacao local");
        log.info("Pagamento simulado. pharmacyId={} subscriptionId={} approved={}", pharmacyId, subscription.id, approved);
    }

    @Transactional
    public boolean acceptWebhook(String signature, String requestId, String dataId, JsonNode payload) {
        if (!verifier.configured()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Webhook do Mercado Pago não configurado");
        if (!verifier.verify(signature, requestId, dataId)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Assinatura do webhook inválida");
        String type = text(payload, "type");
        String action = text(payload, "action");
        String eventId = text(payload, "id");
        if (eventId == null) eventId = type + ":" + dataId + ":" + action;
        BillingWebhookEvent event = new BillingWebhookEvent();
        event.providerEventId = eventId;
        event.eventType = type == null ? "unknown" : type;
        event.resourceId = dataId;
        event.payload = payload.toString();
        BillingWebhookEvent previous = events.findByProviderEventId(eventId).orElse(null);
        if (previous != null && !"FAILED".equals(previous.processingStatus)) {
            log.debug("Webhook duplicado ignorado. eventId={} type={} resourceId={}", eventId, type, dataId);
            return true;
        }
        if (previous != null) event = previous;
        else events.saveAndFlush(event);
        try {
            processWebhook(type, dataId);
            event.processingStatus = "PROCESSED";
            event.processedAt = Instant.now();
            log.info("Webhook processado. eventId={} type={} resourceId={}", eventId, type, dataId);
        } catch (RuntimeException failure) {
            event.processingStatus = "FAILED";
            event.attempts++;
            event.lastError = failure.getMessage() == null ? "Falha ao consultar o Mercado Pago" : failure.getMessage().substring(0, Math.min(1000, failure.getMessage().length()));
            log.error("Falha ao processar webhook. eventId={} type={} resourceId={} errorType={}",
                eventId, type, dataId, failure.getClass().getSimpleName());
        }
        events.save(event);
        return true;
    }

    @Transactional
    public boolean reprocessFailedEvent(String eventId) {
        BillingWebhookEvent event = events.findById(eventId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento não encontrado"));
        if (!"FAILED".equals(event.processingStatus)) return false;
        try {
            processWebhook(event.eventType, event.resourceId);
            event.processingStatus = "PROCESSED";
            event.processedAt = Instant.now();
            event.lastError = null;
            log.info("Webhook reprocessado. eventId={} type={} resourceId={}",
                event.providerEventId, event.eventType, event.resourceId);
        } catch (Exception exception) {
            event.attempts++;
            event.lastError = exception.getMessage() == null ? "Falha ao reprocessar evento" : exception.getMessage().substring(0, Math.min(1000, exception.getMessage().length()));
            events.save(event);
            log.warn("Reprocessamento de webhook falhou. eventId={} type={} errorType={}",
                event.providerEventId, event.eventType, exception.getClass().getSimpleName());
            return false;
        }
        events.save(event);
        return true;
    }

    private void processWebhook(String type, String resourceId) {
        if (type == null || resourceId == null) return;
        if (type.equals("subscription_preapproval")) {
            updateSubscription(mercadoPago.getSubscription(resourceId));
        } else if (type.equals("subscription_authorized_payment")) {
            JsonNode charge = mercadoPago.getAuthorizedPayment(resourceId);
            String paymentId = text(charge, "payment_id");
            String subscriptionId = text(charge, "preapproval_id");
            if (paymentId != null && subscriptionId != null) updatePayment(mercadoPago.getPayment(paymentId), subscriptionId);
        } else if (type.equals("payment")) {
            JsonNode payment = mercadoPago.getPayment(resourceId);
            String reference = text(payment, "external_reference");
            subscriptions.findByExternalReference(reference).ifPresent(s -> updatePayment(payment, s.providerSubscriptionId));
        }
    }

    private void updateSubscription(JsonNode remote) {
        String providerId = text(remote, "id");
        if (providerId == null) return;
        subscriptions.findByProviderSubscriptionId(providerId).ifPresent(subscription -> {
            String oldStatus = subscription.status;
            String status = text(remote, "status");
            if ("cancelled".equalsIgnoreCase(status)) {
                subscription.status = "CANCELED";
                subscription.canceledAt = Instant.now();
            } else if ("paused".equalsIgnoreCase(status) && !"CANCELED".equals(subscription.status)) {
                subscription.status = "OVERDUE";
            }
            JsonNode recurring = remote.path("auto_recurring");
            subscription.nextPaymentAt = instant(recurring.path("next_payment_date").asText(null));
            boolean hasTrial = plans.findById(subscription.planId).map(plan -> plan.trialDays > 0).orElse(false);
            if (hasTrial) subscription.trialEndsAt = subscription.nextPaymentAt;
            if ("authorized".equalsIgnoreCase(status) && "PENDING".equals(subscription.status)) {
                if (hasTrial && subscription.trialEndsAt != null && subscription.trialEndsAt.isAfter(Instant.now())) {
                    subscription.status = "TRIAL";
                } else {
                    subscription.status = "ACTIVE";
                    if (subscription.nextPaymentAt != null) subscription.currentPeriodEndsAt = subscription.nextPaymentAt;
                }
            }
            if (!oldStatus.equals(subscription.status)) recordStatus(subscription, oldStatus, subscription.status, "Atualização recebida do Mercado Pago");
        });
    }

    private void updatePayment(JsonNode payment, String providerSubscriptionId) {
        BillingSubscription subscription = subscriptions.findByProviderSubscriptionId(providerSubscriptionId).orElse(null);
        if (subscription == null) return;
        String paymentId = text(payment, "id");
        if (paymentId == null) return;
        BillingPayment local = payments.findAllBySubscriptionIdOrderByCreatedAtDesc(subscription.id).stream()
            .filter(p -> paymentId.equals(p.providerPaymentId)).findFirst().orElseGet(BillingPayment::new);
        local.subscriptionId = subscription.id;
        local.providerPaymentId = paymentId;
        local.providerStatus = text(payment, "status");
        local.status = switch (String.valueOf(local.providerStatus)) {
            case "approved" -> "APPROVED";
            case "rejected", "cancelled" -> "REJECTED";
            default -> "PENDING";
        };
        local.amount = decimal(payment.path("transaction_amount"), subscription.amount);
        local.feeAmount = fee(payment.path("fee_details"));
        local.netAmount = decimal(payment.path("transaction_details").path("net_received_amount"), null);
        local.approvedAt = "APPROVED".equals(local.status) ? instant(text(payment, "date_approved")) : null;
        payments.save(local);
        String oldStatus = subscription.status;
        if ("APPROVED".equals(local.status)) {
            subscription.status = "ACTIVE";
            java.time.ZonedDateTime periodEnd = Instant.now().atZone(java.time.ZoneOffset.UTC);
            subscription.currentPeriodEndsAt = ("ANNUAL".equals(subscription.billingPeriod) ? periodEnd.plusYears(1) : periodEnd.plusMonths(1)).toInstant();
            subscription.nextPaymentAt = subscription.currentPeriodEndsAt;
        } else if ("REJECTED".equals(local.status) && !"ACTIVE".equals(subscription.status)) {
            subscription.status = "OVERDUE";
        }
        if (!oldStatus.equals(subscription.status)) recordStatus(subscription, oldStatus, subscription.status, "Status atualizado por confirmação de pagamento");
    }

    private void recordStatus(BillingSubscription subscription, String oldStatus, String newStatus, String note) {
        BillingSubscriptionHistory entry = new BillingSubscriptionHistory();
        entry.subscriptionId = subscription.id;
        entry.oldStatus = oldStatus;
        entry.newStatus = newStatus;
        entry.note = note;
        history.save(entry);
        log.info("Status de assinatura alterado. subscriptionId={} from={} to={} reason={}",
            subscription.id, oldStatus == null ? "NONE" : oldStatus, newStatus, note);
    }

    private BigDecimal fee(JsonNode details) {
        if (!details.isArray()) return null;
        BigDecimal total = BigDecimal.ZERO;
        for (JsonNode item : details) total = total.add(decimal(item.path("amount"), BigDecimal.ZERO));
        return total;
    }

    private BigDecimal decimal(JsonNode node, BigDecimal fallback) {
        return node == null || node.isMissingNode() || node.isNull() || !node.isNumber() ? fallback : node.decimalValue();
    }

    private Instant instant(String value) {
        if (value == null || value.isBlank()) return null;
        try { return Instant.parse(value); } catch (RuntimeException ignored) { return null; }
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.path(field).isMissingNode() || node.path(field).isNull()) return null;
        String value = node.path(field).asText();
        return value.isBlank() ? null : value;
    }

    public record CheckoutRequest(@jakarta.validation.constraints.NotBlank String planId,
                                  @jakarta.validation.constraints.NotBlank String billingPeriod,
                                  @jakarta.validation.constraints.Email @jakarta.validation.constraints.NotBlank String payerEmail) {}
    public record CheckoutResponse(String id, String status, String checkoutUrl) {}
    public record SubscriptionResponse(String id, String status, String billingPeriod, BigDecimal amount,
                                       String payerEmail, Instant nextPaymentAt, Instant trialEndsAt,
                                       Instant currentPeriodEndsAt, String checkoutUrl, String planName) {}
    public record PaymentResponse(String id, String status, BigDecimal amount, BigDecimal feeAmount,
                                  BigDecimal netAmount, Instant approvedAt, String providerStatus) {}
}
