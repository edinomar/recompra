package br.com.redenova.recompra;

import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {
    private final ReminderService service;

    public ReminderController(ReminderService service) {
        this.service = service;
    }

    /** Dispara a rotina de avisos na hora (útil para testar). */
    @PostMapping("/run")
    public Map<String, Integer> run(@AuthenticationPrincipal AuthenticatedUser user) {
        return Map.of("sent", service.sendDue(user.pharmacyId()));
    }
}
