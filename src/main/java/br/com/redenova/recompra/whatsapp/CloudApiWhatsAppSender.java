package br.com.redenova.recompra.whatsapp;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Envio pela API oficial do WhatsApp Business (Cloud API, da Meta).
 * Mensagens iniciadas pela loja exigem um modelo (template) aprovado, com 3 variáveis:
 * {{1}} nome do cliente, {{2}} medicamento, {{3}} data (dd/MM).
 */
@Component
@ConditionalOnProperty(name = "recompra.whatsapp.provider", havingValue = "cloud")
public class CloudApiWhatsAppSender implements WhatsAppSender {
    private final RestClient http = RestClient.create();
    private final String url;
    private final String token;
    private final String template;
    private final String language;

    public CloudApiWhatsAppSender(@Value("${recompra.whatsapp.api-version}") String version,
                                  @Value("${recompra.whatsapp.phone-number-id}") String phoneNumberId,
                                  @Value("${recompra.whatsapp.token}") String token,
                                  @Value("${recompra.whatsapp.template}") String template,
                                  @Value("${recompra.whatsapp.language}") String language) {
        if (phoneNumberId.isBlank() || token.isBlank()) {
            throw new IllegalStateException("Defina WHATSAPP_PHONE_NUMBER_ID e WHATSAPP_TOKEN para usar o provider 'cloud'.");
        }
        this.url = "https://graph.facebook.com/" + version + "/" + phoneNumberId + "/messages";
        this.token = token;
        this.template = template;
        this.language = language;
    }

    @Override
    public void send(String phone, String clientName, String medicine, LocalDate runOutDate) {
        List<Map<String, String>> params = List.of(
                text(Phones.firstName(clientName)),
                text(medicine),
                text(runOutDate.format(DateTimeFormatter.ofPattern("dd/MM"))));
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", Phones.normalize(phone),
                "type", "template",
                "template", Map.of(
                        "name", template,
                        "language", Map.of("code", language),
                        "components", List.of(Map.of("type", "body", "parameters", params))));
        http.post()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    private static Map<String, String> text(String t) {
        return Map.of("type", "text", "text", t);
    }
}
