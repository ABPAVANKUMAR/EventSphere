package com.eventsphere.entity;

public enum EventStatus {
    DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, CANCELLED,
    PUBLISHED, REGISTRATION_OPEN, REGISTRATION_CLOSED, COMPLETED,
    REQUIRES_MODIFICATION, POSTPONED;

    public boolean isPublic() {
        return this == APPROVED || this == PUBLISHED || this == REGISTRATION_OPEN || this == REGISTRATION_CLOSED;
    }

    public boolean isRegisterable() {
        return this == APPROVED || this == PUBLISHED || this == REGISTRATION_OPEN;
    }
}
