package com.fitness.aiservice.service;

import com.fitness.aiservice.model.Recommendation;
import com.fitness.aiservice.repository.RecommendationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private RecommendationRepository recommendationRepository;

    @InjectMocks
    private RecommendationService recommendationService;

    @Test
    void getUserRecommendationReturnsRepositoryResults() {
        List<Recommendation> recommendations = List.of(
                Recommendation.builder().id("recommendation-1").userId("user-1").build(),
                Recommendation.builder().id("recommendation-2").userId("user-1").build()
        );
        when(recommendationRepository.findByUserId("user-1")).thenReturn(recommendations);

        List<Recommendation> result = recommendationService.getUserRecommendation("user-1");

        assertEquals(recommendations, result);
        verify(recommendationRepository).findByUserId("user-1");
    }

    @Test
    void getActivityRecommendationReturnsMatch() {
        Recommendation recommendation = Recommendation.builder()
                .activityId("activity-1")
                .recommendation("Good session")
                .build();
        when(recommendationRepository.findByActivityId("activity-1"))
                .thenReturn(Optional.of(recommendation));

        assertEquals(recommendation, recommendationService.getActivityRecommendation("activity-1"));
    }

    @Test
    void getActivityRecommendationFailsWhenNoMatchExists() {
        when(recommendationRepository.findByActivityId("missing-activity"))
                .thenReturn(Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> recommendationService.getActivityRecommendation("missing-activity"));

        assertEquals("No recommendation found for this activity: missing-activity", error.getMessage());
    }
}
