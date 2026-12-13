package com.eventsphere.config;

import com.eventsphere.entity.EventCategory;
import com.eventsphere.entity.Role;
import com.eventsphere.repository.EventCategoryRepository;
import com.eventsphere.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReferenceDataInitializer implements CommandLineRunner {
    private static final List<String> ROLES = List.of("ADMIN", "INSTITUTION_ADMIN", "ORGANIZER", "STUDENT");
    private static final List<String> CATEGORIES = List.of(
            "Technical", "Non-Technical", "Cultural", "Sports", "Academic", "Innovation",
            "Entrepreneurship", "Hackathon", "Workshop", "Seminar", "Conference",
            "Research", "Coding Competition", "Robotics", "Artificial Intelligence", "Management",
            "Social Service", "Other"
    );

    private final RoleRepository roles;
    private final EventCategoryRepository categories;

    public ReferenceDataInitializer(RoleRepository roles, EventCategoryRepository categories) {
        this.roles = roles;
        this.categories = categories;
    }

    @Override
    public void run(String... args) {
        ROLES.stream()
                .filter(name -> roles.findByName(name).isEmpty())
                .map(Role::new)
                .forEach(roles::save);
        CATEGORIES.stream()
                .filter(name -> categories.findByName(name).isEmpty())
                .map(name -> new EventCategory(null, name))
                .forEach(categories::save);
    }
}
