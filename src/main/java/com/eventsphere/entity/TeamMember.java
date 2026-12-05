package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(uniqueConstraints=@UniqueConstraint(name="uk_team_member", columnNames={"team_id","user_id"}))
@Getter @Setter @NoArgsConstructor
public class TeamMember {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private Team team;
    @ManyToOne(optional=false) private User user;
    private boolean accepted;
}
