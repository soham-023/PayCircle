package com.paycircle.service;

import com.paycircle.repository.ActivityLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {

    @Mock
    private ActivityLogRepository activityLogRepository;

    @InjectMocks
    private ActivityService activityService;

    private int requestedPageSize(int limit) {
        when(activityLogRepository.findUserFeed(eq(1L), any(Pageable.class))).thenReturn(List.of());
        activityService.getUserFeed(1L, limit);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(activityLogRepository).findUserFeed(eq(1L), page.capture());
        return page.getValue().getPageSize();
    }

    @Test
    @DisplayName("limit=0 is raised to one entry instead of failing")
    void zeroLimitBecomesOne() {
        assertEquals(1, requestedPageSize(0));
    }

    @Test
    @DisplayName("negative limits are raised to one entry")
    void negativeLimitBecomesOne() {
        assertEquals(1, requestedPageSize(-5));
    }

    @Test
    @DisplayName("oversized limits are capped at MAX_LIMIT")
    void hugeLimitIsCapped() {
        assertEquals(ActivityService.MAX_LIMIT, requestedPageSize(10_000));
    }

    @Test
    @DisplayName("group activity uses the same clamp")
    void groupActivityIsClamped() {
        when(activityLogRepository.findByGroupIdOrderByCreatedAtDesc(eq(4L), any(Pageable.class))).thenReturn(List.of());
        activityService.getGroupActivities(4L, 500);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(activityLogRepository).findByGroupIdOrderByCreatedAtDesc(eq(4L), page.capture());
        assertEquals(ActivityService.MAX_LIMIT, page.getValue().getPageSize());
    }

    @Test
    @DisplayName("sensible limits pass through unchanged")
    void normalLimitUnchanged() {
        assertEquals(30, ActivityService.clampLimit(30));
    }
}
