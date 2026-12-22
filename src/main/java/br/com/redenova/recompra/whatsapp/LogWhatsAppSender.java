package br.com.redenova.recompra.whatsapp;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Modo de teste: não envia nada, só mostra no log a mensagem que seria enviada. */
@Component
@ConditionalOnProperty(name = "recompra.whatsapp.provider", havingValue = "log", matchIfMissing = true)
public class LogWhatsAppSender implements WhatsAppSender {
    private static final Logger log = LoggerFactory.getLogger(LogWhatsAppSender.class);

    @Override
    public void send(String phone, String clientName, String medicine, LocalDate runOutDate) {
        log.info("[TESTE] WhatsApp para {}: Olá, {}! Seu {} deve acabar em {}.", Phones.normalize(phone),
                Phones.firstName(clientName), medicine, runOutDate.format(DateTimeFormatter.ofPattern("dd/MM")));
    }
}
