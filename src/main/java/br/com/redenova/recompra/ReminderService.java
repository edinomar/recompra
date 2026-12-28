package br.com.redenova.recompra;

import br.com.redenova.recompra.whatsapp.WhatsAppSender;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Todo dia (horário em recompra.reminder.cron) avisa por WhatsApp os clientes cujo
 * medicamento está dentro do prazo de alerta. Cada ciclo de estoque gera um único aviso:
 * quando a recompra é registrada, o stockDate avança e um novo aviso passa a ser possível.
 */
@Service
public class ReminderService {
    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private final MedicationRepository meds;
    private final ClientRepository clients;
    private final WhatsAppSender sender;
    private final ZoneId zone;

    public ReminderService(MedicationRepository meds, ClientRepository clients, WhatsAppSender sender,
                           @Value("${recompra.timezone}") String timezone) {
        this.meds = meds;
        this.clients = clients;
        this.sender = sender;
        this.zone = ZoneId.of(timezone);
    }

    @Scheduled(cron = "${recompra.reminder.cron}", zone = "${recompra.timezone}")
    public void scheduledRun() {
        sendDue();
    }

    @Transactional
    public int sendDue() {
        return sendDue(null);
    }

    @Transactional
    public int sendDue(String pharmacyId) {
        LocalDate today = LocalDate.now(zone);
        int sent = 0;
        int due = 0;
        int skippedNoPhone = 0;
        int failed = 0;
        var dueClients = pharmacyId == null ? clients.findAllByOrderByNameAsc() : clients.findAllByPharmacyIdOrderByNameAsc(pharmacyId);
        for (Client c : dueClients) {
            if (c.phone == null || c.phone.isBlank()) {
                skippedNoPhone++;
                continue;
            }
            for (Medication m : c.medications) {
                if (m.perDay <= 0 || m.stockDate == null) continue;
                long elapsed = ChronoUnit.DAYS.between(m.stockDate, today);
                double remaining = Math.max(0, m.stock - m.perDay * elapsed);
                long daysLeft = (long) Math.floor(remaining / m.perDay);
                if (daysLeft > m.alertDays) continue;
                if (m.lastNotifiedOn != null && !m.lastNotifiedOn.isBefore(m.stockDate)) continue;
                due++;

                String medicine = m.name + (m.dose != null && !m.dose.isBlank() ? " " + m.dose : "");
                try {
                    sender.send(c.phone, c.name, medicine, today.plusDays(daysLeft));
                    m.lastNotifiedOn = today;
                    meds.save(m);
                    sent++;
                } catch (Exception e) {
                    failed++;
                    log.warn("Falha ao enviar lembrete. pharmacyId={} clientId={} medicationId={} errorType={}",
                        c.pharmacyId, c.id, m.id, e.getClass().getSimpleName());
                }
            }
        }
        log.info("Rotina de lembretes concluída. pharmacyScope={} clients={} due={} sent={} failed={} skippedNoPhone={}",
            pharmacyId == null ? "all" : pharmacyId, dueClients.size(), due, sent, failed, skippedNoPhone);
        return sent;
    }
}
