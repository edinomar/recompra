package br.com.redenova.recompra;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MercadoPagoWebhookVerifier {
    private final String secret;

    public MercadoPagoWebhookVerifier(@Value("${recompra.mercadopago.webhook-secret:}") String secret) {
        this.secret = secret;
    }

    public boolean configured() { return secret != null && !secret.isBlank(); }

    public boolean verify(String signature, String requestId, String dataId) {
        if (!configured() || signature == null || dataId == null || dataId.isBlank()) return false;
        Map<String, String> values = new HashMap<>();
        for (String part : signature.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2) values.put(pair[0], pair[1]);
        }
        String timestamp = values.get("ts");
        String receivedHash = values.get("v1");
        if (timestamp == null || receivedHash == null) return false;
        StringBuilder manifest = new StringBuilder("id:").append(dataId.toLowerCase()).append(';');
        if (requestId != null && !requestId.isBlank()) manifest.append("request-id:").append(requestId).append(';');
        manifest.append("ts:").append(timestamp).append(';');
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(manifest.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder actual = new StringBuilder();
            for (byte value : digest) actual.append(String.format("%02x", value));
            return MessageDigest.isEqual(actual.toString().getBytes(StandardCharsets.US_ASCII),
                receivedHash.toLowerCase().getBytes(StandardCharsets.US_ASCII));
        } catch (Exception exception) {
            throw new IllegalStateException("Falha ao validar assinatura do webhook", exception);
        }
    }
}
