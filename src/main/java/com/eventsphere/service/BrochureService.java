package com.eventsphere.service;

import com.eventsphere.entity.BrochureStatus;
import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventBrochure;
import com.eventsphere.entity.User;
import com.eventsphere.repository.EventBrochureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Versioned brochure lifecycle on top of FileStorageService.
 * Invariants:
 * - at most one "current" brochure per event (latest non-superseded/non-removed);
 * - uploading a replacement supersedes the previous pending/correction-requested
 *   version (its row and physical file are preserved for history/audit);
 * - only an APPROVED brochure of a public event is served to students
 *   (enforced in FileController, re-checked here via approvedForPublic).
 */
@Service
public class BrochureService {

    private final EventBrochureRepository brochures;
    private final FileStorageService storage;

    public BrochureService(EventBrochureRepository brochures, FileStorageService storage) {
        this.brochures = brochures;
        this.storage = storage;
    }

    /** Registers a freshly stored brochure file as the next version (PENDING) and points the event at it. */
    @Transactional
    public EventBrochure registerUpload(Event event, User uploader, FileStorageService.StoredFile stored) {
        List<EventBrochure> existing = brochures.findByEventOrderByVersionNumberDesc(event);
        int nextVersion = existing.stream().mapToInt(EventBrochure::getVersionNumber).max().orElse(0) + 1;
        for (EventBrochure previous : existing) {
            if (previous.getStatus() == BrochureStatus.PENDING
                    || previous.getStatus() == BrochureStatus.CORRECTION_REQUESTED) {
                previous.setStatus(BrochureStatus.SUPERSEDED);
                brochures.save(previous);
            }
        }
        EventBrochure brochure = new EventBrochure();
        brochure.setEvent(event);
        brochure.setVersionNumber(nextVersion);
        brochure.setOriginalFilename(stored.originalFilename());
        brochure.setStoredFilename(stored.key());
        brochure.setMimeType(stored.contentType());
        brochure.setFileSize(stored.size());
        brochure.setUploadedBy(uploader);
        brochure.setUploadedAt(Instant.now());
        brochure.setStatus(BrochureStatus.PENDING);
        brochure = brochures.save(brochure);
        event.setBrochureUrl(stored.key());
        return brochure;
    }

    /** Latest brochure that is neither superseded nor removed (any review status). */
    public Optional<EventBrochure> latestBrochure(Event event) {
        return brochures.findByEventOrderByVersionNumberDesc(event).stream()
                .filter(b -> b.getStatus() != BrochureStatus.SUPERSEDED && b.getStatus() != BrochureStatus.REMOVED)
                .findFirst();
    }

    /** Latest APPROVED brochure — the only version students may see. */
    public Optional<EventBrochure> approvedBrochure(Event event) {
        return brochures.findFirstByEventAndStatusOrderByVersionNumberDesc(event, BrochureStatus.APPROVED);
    }

    public Optional<EventBrochure> approvedForPublic(Event event) {
        if (event == null || !event.getStatus().isPublic()) return Optional.empty();
        return approvedBrochure(event);
    }

    @Transactional
    public void approveLatest(Event event, String reviewerEmail) {
        latestBrochure(event).filter(b -> b.getStatus() == BrochureStatus.PENDING).ifPresent(b -> {
            b.setStatus(BrochureStatus.APPROVED);
            b.setReviewedBy(reviewerEmail);
            b.setReviewedAt(Instant.now());
            b.setCorrectionReason(null);
            brochures.save(b);
        });
    }

    @Transactional
    public EventBrochure requestCorrection(Event event, String reviewerEmail, String reason) {
        EventBrochure latest = latestBrochure(event)
                .orElseThrow(() -> new IllegalArgumentException("This event has no brochure to correct."));
        if (latest.getStatus() != BrochureStatus.PENDING)
            throw new IllegalArgumentException("Only a brochure awaiting review can be sent back for correction.");
        latest.setStatus(BrochureStatus.CORRECTION_REQUESTED);
        latest.setCorrectionReason(reason.trim());
        latest.setReviewedBy(reviewerEmail);
        latest.setReviewedAt(Instant.now());
        return brochures.save(latest);
    }

    /** Removes the current brochure (rows/files preserved as REMOVED history). Returns true if one was current. */
    @Transactional
    public boolean removeCurrent(Event event) {
        Optional<EventBrochure> latest = latestBrochure(event);
        if (latest.isEmpty()) {
            event.setBrochureUrl(null);
            return false;
        }
        EventBrochure b = latest.get();
        b.setStatus(BrochureStatus.REMOVED);
        brochures.save(b);
        event.setBrochureUrl(null);
        return true;
    }

    public boolean storageFileExists(EventBrochure brochure) {
        return brochure != null && storage.exists(brochure.getStoredFilename());
    }
}
