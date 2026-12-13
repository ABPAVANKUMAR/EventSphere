package com.eventsphere.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Institution {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String name;
    @Column(nullable=false, unique=true) private String code;
    private String institutionType;
    @ManyToOne private University university;
    private String state;
    private String city;
    @Column(length=1000) private String address;
    private String email;
    private String website;
    private String contact;
    private String logoUrl;
    private boolean verified;
    private String verifiedBy;
    private java.time.Instant verifiedAt;
    private String country = "India";
}
