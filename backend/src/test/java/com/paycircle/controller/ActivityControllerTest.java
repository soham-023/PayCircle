package com.paycircle.controller;

import com.paycircle.entity.User;
import com.paycircle.exception.UnauthorizedException;
import com.paycircle.service.ActivityService;
import com.paycircle.service.GroupService;
import com.paycircle.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityControllerTest {

    @Mock
    private ActivityService activityService;

    @Mock
    private GroupService groupService;

    @Mock
    private UserService userService;

    @InjectMocks
    private ActivityController controller;

    @BeforeEach
    void currentUser() {
        User me = new User();
        me.setId(7L);
        when(userService.getCurrentAuthenticatedUser()).thenReturn(me);
    }

    @Test
    @DisplayName("group activity is returned to a member")
    void memberCanReadGroupActivity() {
        when(activityService.getGroupActivities(3L, 30)).thenReturn(List.of());

        assertEquals(200, controller.getGroupActivities(3L, 30).getStatusCode().value());
        verify(groupService).validateMembership(3L, 7L);
    }

    @Test
    @DisplayName("non-members are refused before any activity is loaded")
    void nonMemberIsRefused() {
        doThrow(new UnauthorizedException("Access denied")).when(groupService).validateMembership(3L, 7L);

        assertThrows(UnauthorizedException.class, () -> controller.getGroupActivities(3L, 30));
        verify(activityService, never()).getGroupActivities(anyLong(), anyInt());
    }
}
