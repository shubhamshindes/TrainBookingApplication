package com.example.IRCTC.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantServiceTest {

    @Test
    void routesHowToQuestionsToHelpDocumentsInsteadOfLiveLookup() {
        assertFalse(AssistantService.asksForLiveAvailability("How do I refresh available seats?"));
        assertFalse(AssistantService.asksForLiveAvailability("Where do I find my train bookings?"));
        assertFalse(AssistantService.asksForLiveAvailability("How can I search trains by route?"));
    }

    @Test
    void routesCurrentAvailabilityQuestionsToLiveLookup() {
        assertTrue(AssistantService.asksForLiveAvailability("How many seats are available on train 123?"));
        assertTrue(AssistantService.asksForLiveAvailability("Show me trains available right now"));
    }

    @Test
    void routesTrainSearchAndRouteQuestionsToLiveLookup() {
        assertTrue(AssistantService.asksForLiveAvailability("Find trains from Boston to New York"));
        assertTrue(AssistantService.asksForLiveAvailability("Which trains go from Delhi to Mumbai?"));
        assertTrue(AssistantService.asksForLiveAvailability("Show me all trains"));
    }

    @Test
    void distinguishesBookingInstructionsFromRequestsForPersonalBookings() {
        assertFalse(AssistantService.isPersonalBookingsQuestion("Where do I see my bookings?"));
        assertFalse(AssistantService.isPersonalBookingsQuestion("How do I find my bookings?"));
        assertTrue(AssistantService.isPersonalBookingsQuestion("Show me my current bookings"));
        assertTrue(AssistantService.isPersonalBookingsQuestion("How many bookings do I have?"));
    }

    @Test
    void recognizesShortFollowUpsThatNeedConversationContext() {
        assertTrue(AssistantService.isFollowUpQuestion("What about those?"));
        assertTrue(AssistantService.isFollowUpQuestion("And which has more seats?"));
        assertFalse(AssistantService.isFollowUpQuestion("How do I cancel a booking?"));
        assertFalse(AssistantService.isFollowUpQuestion("Find trains from Delhi to Mumbai"));
    }

    @Test
    void fallbackIncludesMultipleRelevantExcerptsAndExplainsAiIsUnavailable() {
        String answer = AssistantService.fallbackHelpAnswer(List.of(
                new VectorStore.Chunk("faq.md", "[faq.md]\n## Cancel a reservation\nCancel from My bookings."),
                new VectorStore.Chunk("policy.md", "[policy.md]\nA cancellation does not automatically issue a refund.")
        ), "AI is unavailable. Relevant app guidance:");

        assertTrue(answer.contains("AI is unavailable"));
        assertTrue(answer.contains("Cancel from My bookings."));
        assertTrue(answer.contains("does not automatically issue a refund."));
    }
}
