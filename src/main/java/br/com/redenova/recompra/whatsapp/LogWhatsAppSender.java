package br.com.redenova.recompra.whatsapp;

import java.time.LocalDate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Simula o envio; o resultado agregado é registrado pelo ReminderService. */
@Component
@ConditionalOnProperty(name = "recompra.whatsapp.provider", havingValue = "log", matchIfMissing = true)
public class LogWhatsAppSender implements WhatsAppSender {
    @Override
    public void send(String phone, String clientName, String medicine, LocalDate runOutDate) {
        // Intencionalmente sem log por mensagem para evitar ruído e dados pessoais.
    }
}
