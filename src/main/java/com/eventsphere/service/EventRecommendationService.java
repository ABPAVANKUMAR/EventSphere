package com.eventsphere.service;

import com.eventsphere.entity.Event;
import com.eventsphere.entity.EventStatus;
import com.eventsphere.entity.StudentProfile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class EventRecommendationService {
    private final EventEligibilityService eligibility;

    public EventRecommendationService(EventEligibilityService eligibility) {
        this.eligibility = eligibility;
    }

    public List<Recommendation> recommend(Collection<Event> events, StudentProfile profile, int limit) {
        if (profile == null || limit <= 0) return List.of();

        return events.stream()
                .filter(event -> event.getStatus() == EventStatus.APPROVED)
                .filter(event -> eligibility.isEligible(event, profile))
                .map(event -> score(event, profile))
                .filter(recommendation -> recommendation.score() > 0)
                .sorted(Comparator.comparingInt(Recommendation::score).reversed()
                        .thenComparing(recommendation -> recommendation.event().getEventDate(),
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(limit)
                .toList();
    }

    private Recommendation score(Event event, StudentProfile profile) {
        List<String> reasons = new ArrayList<>();
        Set<String> preferredCategories = tokens(profile.getPreferredCategories());
        String category = normalize(event.getCategory().getName());
        if (preferredCategories.contains(category)) reasons.add("Preferred category: " + event.getCategory().getName());

        String preferredParticipation = normalize(profile.getPreferredParticipationType());
        if (!preferredParticipation.isEmpty()
                && preferredParticipation.equals(normalize(event.getParticipationType().name())))
            reasons.add("Preferred participation: " + event.getParticipationType().name().toLowerCase(Locale.ROOT));

        String eventText = normalize(String.join(" ",
                safe(event.getName()), safe(event.getShortDescription()), safe(event.getFullDescription()),
                safe(event.getCategory().getName())));
        Set<String> relevantTerms = Stream.of(profile.getInterests(), profile.getTechnicalSkills(),
                        profile.getNonTechnicalSkills())
                .filter(value -> value != null && !value.isBlank())
                .flatMap(value -> tokens(value).stream())
                .collect(Collectors.toSet());
        List<String> matchingTerms = relevantTerms.stream()
                .filter(term -> eventText.contains(term))
                .sorted()
                .toList();
        if (!matchingTerms.isEmpty()) reasons.add("Related interests or skills: " + String.join(", ", matchingTerms));

        int score = (preferredCategories.contains(category) ? 5 : 0)
                + (reasons.stream().anyMatch(reason -> reason.startsWith("Preferred participation")) ? 2 : 0)
                + matchingTerms.size();
        return new Recommendation(event, score, String.join(" · ", reasons));
    }

    private Set<String> tokens(String value) {
        if (value == null || value.isBlank()) return Set.of();
        return Stream.of(value.split("[,;/\\s]+"))
                .map(this::normalize)
                .filter(token -> token.length() >= 3)
                .collect(Collectors.toSet());
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    public record Recommendation(Event event, int score, String reason) {}
}
