package br.com.redenova.recompra;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.Map;

@Service
public class TransactionalEmailService {
    private final RestClient client;
    private final String apiKey;
    private final String from;
    private final String fromName;
    private final String appBaseUrl;

    public TransactionalEmailService(RestClient.Builder builder,
            @Value("${recompra.mail.api-key:}") String apiKey,
            @Value("${recompra.mail.from:}") String from,
            @Value("${recompra.mail.from-name:RedeNova}") String fromName,
            @Value("${recompra.app-base-url}") String appBaseUrl) {
        this.client = builder.baseUrl("https://api.brevo.com/v3").build();
        this.apiKey = apiKey;
        this.from = from;
        this.fromName = fromName;
        this.appBaseUrl = appBaseUrl.replaceAll("/+$", "");
    }

    public void sendVerification(String email, String name, String token) {
        send(email, name, "Confirme seu e-mail", "Seu cadastro na RedeNova est\u00e1 quase pronto.",
            "Confirmar meu e-mail", "/confirmar-email.html?token=" + token, "24 horas",
            "Se voc\u00ea n\u00e3o criou esta conta, pode ignorar esta mensagem.");
    }

    public void sendPasswordReset(String email, String name, String token) {
        send(email, name, "Redefina sua senha", "Recebemos uma solicita\u00e7\u00e3o para trocar a senha da sua conta.",
            "Criar nova senha", "/redefinir-senha.html?token=" + token, "1 hora",
            "Se voc\u00ea n\u00e3o solicitou essa altera\u00e7\u00e3o, ignore esta mensagem. Sua senha atual continua a mesma.");
    }

    private void send(String recipient, String name, String title, String intro,
                      String actionLabel, String path, String expiry, String note) {
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("BREVO_API_KEY nao esta configurada");
        if (from == null || from.isBlank()) throw new IllegalStateException("MAIL_FROM nao esta configurado");
        String link = appBaseUrl + path;
        String greeting = name == null || name.isBlank() ? "Ol\u00e1" : "Ol\u00e1, " + name.trim();
        String subject = title + " | RedeNova";
        String text = greeting + ".\n\n" + intro + "\n\n" + actionLabel + ":\n" + link
            + "\n\nEste link expira em " + expiry + ".\n\n" + note;
        String html = htmlMessage(greeting, title, intro, actionLabel, link, expiry, note);
        client.post().uri("/smtp/email")
            .header("api-key", apiKey)
            .body(Map.of(
                "sender", Map.of("name", fromName, "email", from),
                "to", List.of(Map.of("email", recipient)),
                "subject", subject,
                "htmlContent", html,
                "textContent", text))
            .retrieve().toBodilessEntity();
    }

    private String htmlMessage(String greeting, String title, String intro, String actionLabel,
                               String link, String expiry, String note) {
        return "<!doctype html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"></head>"
            + "<body style=\"margin:0;padding:0;background:#f2f6f3;font-family:Arial,Helvetica,sans-serif;color:#20332c;\">"
            + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"background:#f2f6f3;padding:32px 12px;\"><tr><td align=\"center\">"
            + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"max-width:560px;background:#ffffff;border:1px solid #e1e9e4;border-radius:14px;overflow:hidden;\">"
            + "<tr><td style=\"padding:22px 30px;background:#176b4d;color:#ffffff;font-size:18px;font-weight:700;letter-spacing:.4px;\">REDE<span style=\"color:#b9ebd2;\">NOVA</span></td></tr>"
            + "<tr><td style=\"padding:34px 30px 12px;\"><p style=\"margin:0 0 10px;color:#477461;font-size:13px;font-weight:700;\">"
            + escapeHtml(greeting) + "</p><h1 style=\"margin:0 0 14px;font-size:25px;line-height:1.25;color:#20332c;\">"
            + escapeHtml(title) + "</h1><p style=\"margin:0;color:#586b62;font-size:15px;line-height:1.65;\">"
            + escapeHtml(intro) + "</p></td></tr>"
            + "<tr><td align=\"center\" style=\"padding:24px 30px 20px;\"><a href=\"" + escapeHtml(link)
            + "\" style=\"display:inline-block;padding:14px 24px;border-radius:8px;background:#176b4d;color:#ffffff;text-decoration:none;font-size:15px;font-weight:700;\">"
            + escapeHtml(actionLabel) + "</a></td></tr>"
            + "<tr><td style=\"padding:0 30px 25px;\"><p style=\"margin:0 0 10px;color:#718078;font-size:12px;line-height:1.6;\">"
            + "Se o bot\u00e3o n\u00e3o funcionar, copie e cole este endere\u00e7o no navegador:</p><p style=\"margin:0 0 18px;word-break:break-all;font-size:12px;line-height:1.6;\"><a href=\""
            + escapeHtml(link) + "\" style=\"color:#176b4d;\">" + escapeHtml(link) + "</a></p>"
            + "<p style=\"margin:0 0 8px;color:#718078;font-size:12px;line-height:1.6;\">Este link expira em "
            + escapeHtml(expiry) + ".</p><p style=\"margin:0;color:#718078;font-size:12px;line-height:1.6;\">"
            + escapeHtml(note) + "</p></td></tr></table>"
            + "<p style=\"margin:18px 0 0;color:#8a9991;font-size:11px;line-height:1.5;\">Mensagem autom\u00e1tica da RedeNova. N\u00e3o responda a este e-mail.</p>"
            + "</td></tr></table></body></html>";
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
