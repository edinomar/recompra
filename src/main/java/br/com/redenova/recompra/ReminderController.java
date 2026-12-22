package br.com.redenova.recompra;

import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {
    private final ReminderService service;

    public ReminderController(ReminderService service) {
        this.service = service;
    }

    /** Dispara a rotina de avisos na hora (útil para testar). */
    @PostMapping("/run")
    public Map<String, Integer> run() {
        return Map.of("sent", service.sendDue());
    }
}
