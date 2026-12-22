package br.com.redenova.recompra;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName());
    }

    @GetMapping("/me")
    public SessionResponse current(@AuthenticationPrincipal AuthenticatedUser user) {
        return new SessionResponse(user.id(), user.getUsername(), user.fullName(), user.role(), user.pharmacyId());
    }

    public record CsrfResponse(String token, String headerName) {}
    public record SessionResponse(String id, String email, String name, String role, String pharmacyId) {}
}
