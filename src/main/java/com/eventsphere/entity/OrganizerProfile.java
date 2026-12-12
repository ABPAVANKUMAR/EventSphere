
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

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ApplicationStatus status;

    public boolean isEffectivelyApproved() {
        return status != null ? status == ApplicationStatus.APPROVED : approved;
    }

    public void setStatus(ApplicationStatus status) {
        this.status = status;
        this.approved = status == ApplicationStatus.APPROVED;
    }
}
