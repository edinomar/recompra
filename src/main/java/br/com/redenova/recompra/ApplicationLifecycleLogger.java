package br.com.redenova.recompra;

import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class ApplicationLifecycleLogger {
    private static final Logger log = LoggerFactory.getLogger(ApplicationLifecycleLogger.class);
    private final Environment environment;
    private final String port;

    public ApplicationLifecycleLogger(Environment environment, @Value("${server.port:8080}") String port) {
        this.environment = environment;
        this.port = port;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ready() {
        String[] activeProfiles = environment.getActiveProfiles();
        log.info("Aplicação pronta. port={} profiles={}", port,
            activeProfiles.length == 0 ? "default" : Arrays.toString(activeProfiles));
    }

    @EventListener(ContextClosedEvent.class)
    public void stopping() {
        log.info("Aplicação encerrando.");
    }
}
