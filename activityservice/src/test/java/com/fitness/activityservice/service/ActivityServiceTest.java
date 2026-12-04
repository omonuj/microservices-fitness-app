package com.fitness.activityservice.service;

import com.fitness.activityservice.ActivityRepository;
import com.fitness.activityservice.dto.ActivityRequest;
import com.fitness.activityservice.dto.ActivityResponse;
import com.fitness.activityservice.model.Activity;
import com.fitness.activityservice.model.ActivityType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {

    @Mock
    private ActivityRepository activityRepository;

    @Mock
    private UserValidationService userValidationService;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private ActivityService activityService;

    @BeforeEach
    void setRabbitProperties() {
        ReflectionTestUtils.setField(activityService, "exchange", "activity.exchange");
        ReflectionTestUtils.setField(activityService, "routingKey", "activity.created");
    }

    @Test
    void trackActivitySavesAndPublishesForValidUser() {
        LocalDateTime startTime = LocalDateTime.of(2023, 3, 12, 8, 30);
        LocalDateTime createdAt = startTime.plusMinutes(1);
        LocalDateTime updatedAt = startTime.plusMinutes(2);
        ActivityRequest request = request("user-42", startTime);
        Activity savedActivity = Activity.builder()
                .id("activity-17")
                .userId("user-42")
                .type(ActivityType.RUNNING)
                .duration(35)
                .caloriesBurned(280)
                .startTime(startTime)
                .additionalMetrics(Map.of("distanceKm", 5.2))
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();

        when(userValidationService.validateUser("user-42")).thenReturn(true);
        when(activityRepository.save(any(Activity.class))).thenReturn(savedActivity);

        ActivityResponse response = activityService.trackActivity(request);

        assertAll(
                () -> assertEquals("activity-17", response.getId()),
                () -> assertEquals("user-42", response.getUserId()),
                () -> assertEquals(ActivityType.RUNNING, response.getType()),
                () -> assertEquals(35, response.getDuration()),
                () -> assertEquals(280, response.getCaloriesBurned()),
                () -> assertEquals(startTime, response.getStartTime()),
                () -> assertEquals(createdAt, response.getCreatedAt()),
                () -> assertEquals(updatedAt, response.getUpdatedAt())
        );

        ArgumentCaptor<Activity> saved = ArgumentCaptor.forClass(Activity.class);
        verify(activityRepository).save(saved.capture());
        assertEquals("user-42", saved.getValue().getUserId());
        verify(rabbitTemplate).convertAndSend("activity.exchange", "activity.created", savedActivity);
    }

    @Test
    void trackActivityRejectsInvalidUserBeforeSaving() {
        ActivityRequest request = request("missing-user", LocalDateTime.of(2023, 3, 12, 8, 30));
        when(userValidationService.validateUser("missing-user")).thenReturn(false);

        RuntimeException error = assertThrows(RuntimeException.class, () -> activityService.trackActivity(request));

        assertEquals("Invalid User: missing-user", error.getMessage());
        verify(activityRepository, never()).save(any(Activity.class));
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void trackActivityReturnsSavedResultWhenRabbitPublishFails() {
        ActivityRequest request = request("user-42", LocalDateTime.of(2023, 3, 12, 8, 30));
        Activity savedActivity = Activity.builder()
                .id("activity-18")
                .userId("user-42")
                .type(ActivityType.CYCLING)
                .duration(45)
                .caloriesBurned(320)
                .build();

        when(userValidationService.validateUser("user-42")).thenReturn(true);
        when(activityRepository.save(any(Activity.class))).thenReturn(savedActivity);
        doThrow(new AmqpException("broker unavailable"))
                .when(rabbitTemplate).convertAndSend("activity.exchange", "activity.created", savedActivity);

        ActivityResponse response = activityService.trackActivity(request);

        assertEquals("activity-18", response.getId());
        verify(activityRepository).save(any(Activity.class));
    }

    @Test
    void getUserActivitiesMapsEverySavedActivity() {
        Activity first = Activity.builder().id("activity-1").userId("user-42").type(ActivityType.RUNNING).build();
        Activity second = Activity.builder().id("activity-2").userId("user-42").type(ActivityType.YOGA).build();
        when(activityRepository.findByUserId("user-42")).thenReturn(List.of(first, second));

        List<ActivityResponse> responses = activityService.getUserActivities("user-42");

        assertEquals(2, responses.size());
        assertEquals(List.of("activity-1", "activity-2"), responses.stream().map(ActivityResponse::getId).toList());
        assertEquals(List.of(ActivityType.RUNNING, ActivityType.YOGA), responses.stream().map(ActivityResponse::getType).toList());
    }

    @Test
    void getActivityByIdFailsWhenActivityDoesNotExist() {
        when(activityRepository.findById("missing-activity")).thenReturn(Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> activityService.getActivityById("missing-activity"));

        assertEquals("Activity not found with id: missing-activity", error.getMessage());
    }

    private ActivityRequest request(String userId, LocalDateTime startTime) {
        ActivityRequest request = new ActivityRequest();
        request.setUserId(userId);
        request.setType(ActivityType.RUNNING);
        request.setDuration(35);
        request.setCaloriesBurned(280);
        request.setStartTime(startTime);
        request.setAdditionalMetrics(Map.of("distanceKm", 5.2));
        return request;
    }
}
