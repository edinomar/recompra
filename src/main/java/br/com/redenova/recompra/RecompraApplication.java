package br.com.redenova.recompra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class RecompraApplication {
    public static void main(String[] args) {
        SpringApplication.run(RecompraApplication.class, args);
    }
}
