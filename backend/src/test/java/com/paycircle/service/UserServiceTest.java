package com.paycircle.service;

import com.paycircle.dto.UpdateProfileRequest;
import com.paycircle.entity.User;
import com.paycircle.exception.BadRequestException;
import com.paycircle.exception.ResourceNotFoundException;
import com.paycircle.repository.UserRepository;
import com.paycircle.security.CustomUserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    private User me;

    @BeforeEach
    void signIn() {
        me = new User();
        me.setId(1L);
        me.setName("Asha");
        me.setEmail("asha@example.com");
        me.setPhone("9876543210");
        me.setPassword("x");
        when(userRepository.findById(1L)).thenReturn(Optional.of(me));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomUserPrincipal principal = CustomUserPrincipal.create(me);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("re-saving your own phone with stray spaces is not a conflict")
    void ownPhoneWithSpaces() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPhone(" 9876543210 ");
        when(userRepository.existsByPhone(anyString())).thenReturn(true);

        assertEquals("9876543210", userService.updateProfile(req).getPhone());
        verify(userRepository, never()).existsByPhone(anyString());
    }

    @Test
    @DisplayName("a phone number taken by another account is rejected")
    void takenPhoneRejected() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPhone("9123456780");
        when(userRepository.existsByPhone("9123456780")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> userService.updateProfile(req));
        assertEquals("9876543210", me.getPhone());
    }

    @Test
    @DisplayName("a new free phone number is saved trimmed")
    void newPhoneSavedTrimmed() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPhone(" 9123456780");
        when(userRepository.existsByPhone("9123456780")).thenReturn(false);

        assertEquals("9123456780", userService.updateProfile(req).getPhone());
    }

    @Test
    @DisplayName("search ignores queries shorter than two characters without touching the database")
    void shortSearchQuery() {
        assertTrue(userService.searchUsers(null).isEmpty());
        assertTrue(userService.searchUsers(" a ").isEmpty());
        verify(userRepository, never()).searchUsers(anyString());
    }

    @Test
    @DisplayName("search trims the query and maps matches to summaries")
    void searchTrimsAndMaps() {
        when(userRepository.searchUsers("asha")).thenReturn(List.of(me));

        var results = userService.searchUsers("  asha ");

        assertEquals(1, results.size());
        assertEquals("Asha", results.get(0).getName());
    }

    @Test
    @DisplayName("no authentication in the security context is a 400, not an NPE")
    void noAuthentication() {
        SecurityContextHolder.clearContext();

        assertThrows(BadRequestException.class, () -> userService.getCurrentAuthenticatedUser());
    }

    @Test
    @DisplayName("profile of an unknown user id is not found")
    void unknownProfile() {
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getProfile(404L));
    }

    @Test
    @DisplayName("profile without an id is the signed-in user's own")
    void ownProfile() {
        assertEquals("asha@example.com", userService.getProfile(null).getEmail());
    }
}
