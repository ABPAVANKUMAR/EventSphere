package com.eventsphere.repository;
import com.eventsphere.entity.Certificate;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

public interface CertificateRepository extends JpaRepository<Certificate,Long> {
    Optional<Certificate> findByReference(String reference);
    List<Certificate> findByStudentOrderByIssuedAtDesc(User student);
    boolean existsByEventAndStudentAndType(Event event, User student, String type);
}
