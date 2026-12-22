package br.com.redenova.recompra;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class AuthenticatedUser implements UserDetails {
    private final UserAccount account;

    public AuthenticatedUser(UserAccount account) {
        this.account = account;
    }

    public String id() { return account.id; }
    public String fullName() { return account.fullName; }
    public String pharmacyId() { return account.pharmacyId; }
    public String role() { return account.role; }
    @Override public String getUsername() { return account.email; }
    @Override public String getPassword() { return account.passwordHash; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + account.role));
    }
    @Override public boolean isEnabled() { return account.enabled; }
}
