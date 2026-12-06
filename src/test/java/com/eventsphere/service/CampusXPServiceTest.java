package com.eventsphere.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CampusXPServiceTest {
    private final CampusXPService service=new CampusXPService();

    @Test
    void assignsRanksAndProgressAtBoundaries() {
        assertEquals("Explorer",service.progress(499).rank());
        assertEquals(1,service.progress(499).xpToNextRank());
        assertEquals("Innovator",service.progress(500).rank());
        assertEquals("Champion",service.progress(1500).rank());
        assertEquals("Legend",service.progress(3000).rank());
        assertEquals(100,service.progress(3000).progressPercent());
    }
}
