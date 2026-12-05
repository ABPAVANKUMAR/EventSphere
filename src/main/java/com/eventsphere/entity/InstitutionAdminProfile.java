package com.eventsphere.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class InstitutionAdminProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(optional=false) @JoinColumn(unique=true)
    private User user;
    @ManyToOne(optional=false)
    private Institution institution;
    private boolean approved;
}
