
package com.eventsphere.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class OrganizerProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(unique = true)
    private User user;

    @ManyToOne
    private Institution institution;

    @ManyToOne
    private Department department;

    @Column(length = 2000)
    private String applicationReason;

    @Column(length = 2000)
    private String rejectionReason;

    private boolean approved;
}
