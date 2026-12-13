package com.eventsphere.security;
import com.eventsphere.repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import java.util.Locale;

@Service
public class CustomUserDetailsService implements UserDetailsService {
    private final UserRepository users;
    public CustomUserDetailsService(UserRepository users) { this.users = users; }
    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        var user = users.findByEmailIgnoreCase(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        var authorities = user.getRoles().stream()
                .map(r -> toAuthority(r.getName()))
                .filter(java.util.Objects::nonNull)
                .map(SimpleGrantedAuthority::new)
                .toList();
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail()).password(user.getPassword())
                .authorities(authorities).disabled(!user.isActive()).build();
    }

    static String toAuthority(String roleName) {
        if (roleName == null) return null;
        String normalized = roleName.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "");
        if (normalized.startsWith("ROLE_")) normalized = normalized.substring("ROLE_".length());
        return normalized.isEmpty() ? null : "ROLE_" + normalized;
    }
}
