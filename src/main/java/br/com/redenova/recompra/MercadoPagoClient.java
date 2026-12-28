package br.com.redenova.recompra;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.UUID;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class MercadoPagoClient {
    private final RestClient client;
    private final String accessToken;

    public MercadoPagoClient(RestClient.Builder builder,
                             @Value("${recompra.mercadopago.base-url}") String baseUrl,
                             @Value("${recompra.mercadopago.access-token:}") String accessToken) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.client = builder.baseUrl(baseUrl).requestFactory(requestFactory).build();
        this.accessToken = accessToken;
    }

    public JsonNode createSubscription(Map<String, Object> request, String idempotencyKey) {
        requireToken();
        return client.post().uri("/preapproval").contentType(MediaType.APPLICATION_JSON)
            .header("Authorization", "Bearer " + accessToken)
            .header("X-Idempotency-Key", idempotencyKey)
            .body(request).retrieve().body(JsonNode.class);
    }

    public JsonNode getSubscription(String id) {
        requireToken();
        return client.get().uri("/preapproval/{id}", id)
            .header("Authorization", "Bearer " + accessToken).retrieve().body(JsonNode.class);
    }

    public JsonNode cancelSubscription(String id) {
        requireToken();
        return client.put().uri("/preapproval/{id}", id).contentType(MediaType.APPLICATION_JSON)
            .header("Authorization", "Bearer " + accessToken).body(Map.of("status", "cancelled"))
            .retrieve().body(JsonNode.class);
    }

    public JsonNode getAuthorizedPayment(String id) {
        requireToken();
        return client.get().uri("/authorized_payments/{id}", id)
            .header("Authorization", "Bearer " + accessToken).retrieve().body(JsonNode.class);
    }

    public JsonNode getPayment(String id) {
        requireToken();
        return client.get().uri("/v1/payments/{id}", id)
            .header("Authorization", "Bearer " + accessToken).retrieve().body(JsonNode.class);
    }

    private void requireToken() {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalStateException("MP_ACCESS_TOKEN não configurado");
        }
    }
}
