package com.fitness.userservice.service;

import com.fitness.userservice.dto.RegisterRequest;
import com.fitness.userservice.dto.UserResponse;
import com.fitness.userservice.model.User;
import com.fitness.userservice.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository repository;

    @InjectMocks
    private UserService userService;

    @Test
    void registerCreatesAndReturnsNewUser() {
        RegisterRequest request = request("alex@example.com", "Alex", "Rivera");
        User savedUser = user("user-1", "alex@example.com", "Alex", "Rivera");
        when(repository.existsByEmail("alex@example.com")).thenReturn(false);
        when(repository.save(any(User.class))).thenReturn(savedUser);

        UserResponse response = userService.register(request);

        assertAll(
                () -> assertEquals("user-1", response.getId()),
                () -> assertEquals("alex@example.com", response.getEmail()),
                () -> assertEquals("Alex", response.getFirstName()),
                () -> assertEquals("Rivera", response.getLastName()),
                () -> assertEquals("keycloak-1", response.getKeycloakId()),
                () -> assertEquals("secret-pass", response.getPassword())
        );
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(repository).save(saved.capture());
        assertEquals("keycloak-1", saved.getValue().getKeycloakId());
    }

    @Test
    void registerReturnsExistingUserWithoutSavingAgain() {
        RegisterRequest request = request("alex@example.com", "Alex", "New Name");
        User existing = user("user-1", "alex@example.com", "Alex", "Rivera");
        when(repository.existsByEmail("alex@example.com")).thenReturn(true);
        when(repository.findByEmail("alex@example.com")).thenReturn(existing);

        UserResponse response = userService.register(request);

        assertEquals("Rivera", response.getLastName());
        assertEquals("user-1", response.getId());
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void getUserProfileMapsStoredUser() {
        User stored = user("user-1", "alex@example.com", "Alex", "Rivera");
        when(repository.findById("user-1")).thenReturn(Optional.of(stored));

        UserResponse response = userService.getUserProfile("user-1");

        assertAll(
                () -> assertEquals("user-1", response.getId()),
                () -> assertEquals("alex@example.com", response.getEmail()),
                () -> assertEquals("Alex", response.getFirstName()),
                () -> assertEquals("Rivera", response.getLastName())
        );
    }

    @Test
    void getUserProfileFailsWhenUserDoesNotExist() {
        when(repository.findById("missing-user")).thenReturn(Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> userService.getUserProfile("missing-user"));

        assertEquals("User Not Found", error.getMessage());
    }

    @Test
    void existByUserIdReturnsRepositoryResult() {
        when(repository.existsByKeycloakId("keycloak-1")).thenReturn(true);

        assertTrue(userService.existByUserId("keycloak-1"));
        verify(repository).existsByKeycloakId("keycloak-1");
    }

    @Test
    void existByUserIdReturnsFalseForUnknownUser() {
        when(repository.existsByKeycloakId("unknown")).thenReturn(false);

        assertFalse(userService.existByUserId("unknown"));
    }

    private RegisterRequest request(String email, String firstName, String lastName) {
        RegisterRequest request = new RegisterRequest();
        request.setEmail(email);
        request.setPassword("secret-pass");
        request.setKeycloakId("keycloak-1");
        request.setFirstName(firstName);
        request.setLastName(lastName);
        return request;
    }

    private User user(String id, String email, String firstName, String lastName) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setPassword("secret-pass");
        user.setKeycloakId("keycloak-1");
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setCreatedAt(LocalDateTime.of(2023, 1, 10, 12, 0));
        user.setUpdatedAt(LocalDateTime.of(2023, 1, 11, 12, 0));
        return user;
    }
}
