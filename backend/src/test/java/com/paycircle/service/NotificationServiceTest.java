package com.paycircle.service;

import com.paycircle.entity.Notification;
import com.paycircle.entity.User;
import com.paycircle.enums.NotificationType;
import com.paycircle.exception.ResourceNotFoundException;
import com.paycircle.repository.NotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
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

    @Test
    @DisplayName("send stores an unread notification with every field set")
    void sendStoresUnreadNotification() {
        User recipient = user(5L);

        notificationService.send(recipient, "Added to Group", "Asha added you", NotificationType.MEMBER_JOINED, 42L);

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(saved.capture());
        Notification n = saved.getValue();
        assertSame(recipient, n.getRecipient());
        assertEquals("Added to Group", n.getTitle());
        assertEquals("Asha added you", n.getMessage());
        assertEquals(NotificationType.MEMBER_JOINED, n.getType());
        assertEquals(42L, n.getReferenceId());
        assertFalse(n.getIsRead());
    }

    @Test
    @DisplayName("markAllAsRead flips every notification of the recipient")
    void markAllAsReadFlipsAll() {
        Notification a = notificationFor(1L, false);
        Notification b = notificationFor(1L, true);
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(a, b));

        notificationService.markAllAsRead(1L);

        assertTrue(a.getIsRead());
        assertTrue(b.getIsRead());
        verify(notificationRepository).saveAll(List.of(a, b));
    }

    @Test
    @DisplayName("unread count comes straight from the repository")
    void unreadCount() {
        when(notificationRepository.countByRecipientIdAndIsReadFalse(1L)).thenReturn(3L);

        assertEquals(3L, notificationService.getUnreadCount(1L));
    }

    @Test
    @DisplayName("notifications are mapped to responses in repository order")
    void listMapsInOrder() {
        Notification first = notificationFor(1L, false);
        Notification second = Notification.builder().id(11L).recipient(user(1L)).title("t2").message("m2").isRead(true).build();
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(first, second));

        var result = notificationService.getUserNotifications(1L);

        assertEquals(2, result.size());
        assertEquals(10L, result.get(0).getId());
        assertEquals("t2", result.get(1).getTitle());
        assertTrue(result.get(1).getIsRead());
    }
}
