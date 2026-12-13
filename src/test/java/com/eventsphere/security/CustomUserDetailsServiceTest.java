package com.eventsphere.security;

import com.eventsphere.entity.Role;
import com.eventsphere.entity.User;
import com.eventsphere.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CustomUserDetailsServiceTest {

    private CustomUserDetailsService serviceWithRoles(String... roleNames) {
        User user = new User();
        user.setEmail("admin@eventsphere.com");
        user.setPassword("{bcrypt}hash");
        user.setActive(true);
        for (String name : roleNames) {
            user.getRoles().add(new Role(name));
        }
        UserRepository users = mock(UserRepository.class);
        when(users.findByEmailIgnoreCase("admin@eventsphere.com")).thenReturn(Optional.of(user));
        return new CustomUserDetailsService(users);
    }

    private Set<String> authorities(String... roleNames) {
        return serviceWithRoles(roleNames).loadUserByUsername("admin@eventsphere.com")
                .getAuthorities().stream().map(Object::toString).collect(Collectors.toSet());
    }

    @Test
    void exactRoleNamesBecomeExactAuthorities() {
        assertEquals(Set.of("ROLE_STUDENT", "ROLE_ADMIN"), authorities("STUDENT", "ADMIN"));
    }

    @Test
    void whitespaceAndCaseVariantsAreNormalized() {
        assertEquals(Set.of("ROLE_ADMIN"), authorities("ADMIN "));
        assertEquals(Set.of("ROLE_ADMIN"), authorities(" admin"));
        assertEquals(Set.of("ROLE_ADMIN"), authorities("Admin"));
        assertEquals(Set.of("ROLE_INSTITUTION_ADMIN"), authorities("institution_admin"));
    }

    @Test
    void existingRolePrefixIsNotDoubled() {
        assertEquals(Set.of("ROLE_ADMIN"), authorities("ROLE_ADMIN"));
        assertEquals(Set.of("ROLE_ADMIN"), authorities("role_admin"));
    }

    @Test
    void blankAndNullRoleNamesAreSkipped() {
        assertEquals(Set.of("ROLE_STUDENT"), authorities("STUDENT", "  "));
        assertEquals(Set.of("ROLE_STUDENT"), authorities("STUDENT", null));
    }
}
