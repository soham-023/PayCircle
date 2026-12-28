package com.paycircle.service;

import com.paycircle.entity.Notification;
import com.paycircle.entity.User;
import com.paycircle.exception.ResourceNotFoundException;
import com.paycircle.repository.NotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    private static User user(long id) {
        User u = new User();
        u.setId(id);
        return u;
    }

    private static Notification notificationFor(long recipientId, boolean read) {
        return Notification.builder().id(10L).recipient(user(recipientId)).title("t").message("m").isRead(read).build();
    }

    @Test
    @DisplayName("recipient can mark their own notification as read")
    void recipientMarksAsRead() {
        Notification n = notificationFor(1L, false);
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(n));

        notificationService.markAsRead(10L, 1L);

        assertTrue(n.getIsRead());
        verify(notificationRepository).save(n);
    }

    @Test
    @DisplayName("another user's notification is reported as not found and left unread")
    void otherUsersNotificationIsNotFound() {
        Notification n = notificationFor(1L, false);
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(n));

        assertThrows(ResourceNotFoundException.class, () -> notificationService.markAsRead(10L, 2L));
        assertFalse(n.getIsRead());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("marking an already-read notification does not write again")
    void alreadyReadIsNoOp() {
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(notificationFor(1L, true)));

        notificationService.markAsRead(10L, 1L);

        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("unknown notification id is not found")
    void unknownIdIsNotFound() {
        when(notificationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> notificationService.markAsRead(99L, 1L));
    }
}
