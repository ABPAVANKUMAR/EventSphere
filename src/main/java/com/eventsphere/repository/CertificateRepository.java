package com.eventsphere.repository;
import com.eventsphere.entity.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface CertificateRepository extends JpaRepository<Certificate,Long> { Optional<Certificate> findByReference(String reference); }
