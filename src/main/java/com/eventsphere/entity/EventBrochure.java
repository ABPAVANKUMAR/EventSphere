package com.eventsphere.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Versioned brochure metadata for an event. The physical file lives in the
 * existing local FileStorageService store (key like "brochures/<uuid>.pdf");
 * this row preserves who uploaded which version, when, and its review state.
 * Superseded/removed versions keep their Version rows (and files) for history
 * but are never served publicly.
 */
@Entity
@Table(name = "event_brochures", indexes = {
        @Index(name = "idx_brochure_event_version", columnList = "event_id, version_number"),
        @Index(name = "idx_brochure_stored_filename", columnList = "stored_filename")
})
@Getter @Setter @NoArgsConstructor
public class EventBrochure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "stored_filename", nullable = false, length = 255)
    private String storedFilename;

    @Column(name = "mime_type", nullable = false, length = 100)
    private String mimeType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by_id", nullable = false)
    private User uploadedBy;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BrochureStatus status = BrochureStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String correctionReason;

    @Column(name = "reviewed_by", length = 255)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;
}
