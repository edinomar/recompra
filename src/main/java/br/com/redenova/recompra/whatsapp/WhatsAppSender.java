package br.com.redenova.recompra.whatsapp;

import java.time.LocalDate;

public interface WhatsAppSender {
    void send(String phone, String clientName, String medicine, LocalDate runOutDate);
}
