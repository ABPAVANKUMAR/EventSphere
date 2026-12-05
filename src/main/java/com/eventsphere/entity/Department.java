package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor @AllArgsConstructor
@Table(uniqueConstraints=@UniqueConstraint(name="uk_department_institution_code",
        columnNames={"institution_id","code"}))
public class Department {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String name;
    @Column(nullable=false) private String code;
    @ManyToOne(optional=false) private Institution institution;
    @ManyToOne private User coordinator;
}
