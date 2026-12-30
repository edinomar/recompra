package br.com.redenova.recompra;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration
public class SecurityConfig {
    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private final BillingSubscriptionRepository subscriptions;

    public SecurityConfig(BillingSubscriptionRepository subscriptions) { this.subscriptions = subscriptions; }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            @org.springframework.beans.factory.annotation.Value("${recompra.billing.allow-unsubscribed:true}") boolean allowUnsubscribed,
            @org.springframework.beans.factory.annotation.Value("${recompra.billing.grace-days:7}") int graceDays) throws Exception {
        CookieCsrfTokenRepository csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrf.setCookiePath("/");

        http
            .csrf(config -> config.csrfTokenRepository(csrf)
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                .ignoringRequestMatchers("/api/webhooks/mercadopago"))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login.html", "/login.js", "/login", "/landing.html", "/cadastro.html", "/registration.js", "/confirmar-email.html", "/confirmar-email.js", "/redefinir-senha.html", "/redefinir-senha.js", "/api/public/registration", "/api/public/registration/verify", "/api/public/password-reset/**", "/api/billing/plans", "/api/auth/csrf", "/style.css", "/script.js", "/img/**").permitAll()
                .requestMatchers("/api/webhooks/mercadopago").permitAll()
                .requestMatchers("/admin.html", "/api/admin/**").hasRole("SYSTEM_ADMIN")
                .requestMatchers("/api/pharmacy/users/**").hasRole("PHARMACY_ADMIN")
                .requestMatchers("/api/reminders/**").hasRole("PHARMACY_ADMIN")
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login.html")
                .loginProcessingUrl("/login")
                .usernameParameter("email")
                .successHandler((request, response, authentication) -> {
                    AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
                    boolean systemAdmin = "SYSTEM_ADMIN".equals(user.role());
                    log.info("Login realizado. userId={} role={} pharmacyId={}", user.id(), user.role(), user.pharmacyId());
                    response.sendRedirect(systemAdmin ? "/admin.html" : "/");
                })
                .failureHandler((request, response, exception) -> {
                    log.warn("Falha de login. errorType={}", exception.getClass().getSimpleName());
                    response.sendRedirect("/login.html?error");
                }))
            .logout(logout -> logout.logoutSuccessUrl("/login.html?logout"))
            .addFilterAfter(new BillingAccessFilter(subscriptions, allowUnsubscribed, graceDays), AuthorizationFilter.class)
            .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                if (request.getRequestURI().startsWith("/api/")) {
                    response.sendError(HttpStatus.UNAUTHORIZED.value());
                } else {
                    response.sendRedirect("/login.html");
                }
            }));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
