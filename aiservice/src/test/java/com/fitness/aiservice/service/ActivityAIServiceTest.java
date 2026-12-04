package com.fitness.aiservice.service;

import com.fitness.aiservice.model.Activity;
import com.fitness.aiservice.model.Recommendation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityAIServiceTest {

    @Mock
    private GeminiService geminiService;

    @InjectMocks
    private ActivityAIService activityAIService;

    @Test
    void generateRecommendationParsesAnalysisAndActivitySuggestions() {
        Activity activity = activity();
        String response = """
                {"candidates":[{"content":{"parts":[{"text":"{\\"analysis\\":{\\"overall\\":\\"Strong session\\",\\"pace\\":\\"Steady pace\\",\\"heartRate\\":\\"In range\\",\\"caloriesBurned\\":\\"Good output\\"},\\"improvements\\":[{\\"area\\":\\"Pacing\\",\\"recommendation\\":\\"Start slower\\"}],\\"suggestions\\":[{\\"workout\\":\\"Intervals\\",\\"description\\":\\"Try six short repeats\\"}],\\"safety\\":[\\"Warm up\\"]}"}]}}]}
                """;
        when(geminiService.getAnswer(org.mockito.ArgumentMatchers.anyString())).thenReturn(response);

        Recommendation result = activityAIService.generateRecommendation(activity);

        assertAll(
                () -> assertEquals("activity-1", result.getActivityId()),
                () -> assertEquals("user-1", result.getUserId()),
                () -> assertEquals("RUNNING", result.getActivityType()),
                () -> assertEquals("Overall:Strong session\n\nPace:Steady pace\n\nHeart Rate:In range\n\nCalories:Good output", result.getRecommendation()),
                () -> assertEquals("Pacing: Start slower", result.getImprovements().get(0)),
                () -> assertEquals("Intervals: Try six short repeats", result.getSuggestions().get(0)),
                () -> assertEquals("Warm up", result.getSafety().get(0))
        );
        verify(geminiService).getAnswer(contains("Activity Type: RUNNING"));
    }

    @Test
    void generateRecommendationUsesDefaultsWhenAiResponseHasNoDetails() {
        Activity activity = activity();
        when(geminiService.getAnswer(org.mockito.ArgumentMatchers.anyString())).thenReturn(
                "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{}\"}]}}]}");

        Recommendation result = activityAIService.generateRecommendation(activity);

        assertEquals("No specific improvements provided", result.getImprovements().get(0));
        assertEquals("No specific suggestions provided", result.getSuggestions().get(0));
        assertEquals("Follow general safety guidelines", result.getSafety().get(0));
    }

    @Test
    void generateRecommendationFallsBackWhenAiResponseCannotBeParsed() {
        Activity activity = activity();
        when(geminiService.getAnswer(org.mockito.ArgumentMatchers.anyString())).thenReturn("not-json");

        Recommendation result = activityAIService.generateRecommendation(activity);

        assertAll(
                () -> assertEquals("activity-1", result.getActivityId()),
                () -> assertEquals("user-1", result.getUserId()),
                () -> assertEquals("Unable to generate detailed analysis", result.getRecommendation()),
                () -> assertEquals("Continue with your current routine", result.getImprovements().get(0)),
                () -> assertEquals(3, result.getSafety().size())
        );
    }

    private Activity activity() {
        Activity activity = new Activity();
        activity.setId("activity-1");
        activity.setUserId("user-1");
        activity.setType("RUNNING");
        activity.setDuration(30);
        activity.setCaloriesBurned(250);
        activity.setAdditionalMetrics(Map.of("distanceKm", 5.0));
        return activity;
    }
}
