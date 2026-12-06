package org.flowengine.studio.application;

import org.flowengine.studio.domain.repository.StudioCommentRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 徽章数据集服务行为（F1 清欠的端口化版本）。
 * 行为与原 Mapper 直连版逐项等价：id 白名单、null 语义、cnt/label 映射、异常降级为 null。
 */
@Tag("local")
@ExtendWith(MockitoExtension.class)
class StudioBadgeDatasetApplicationServiceTest {

    @Mock
    private StudioCommentRepository commentRepository;
    @Mock
    private StudioPageRepository pageRepository;
    @InjectMocks
    private StudioBadgeDatasetApplicationService service;

    @Test
    void known_acceptsRegisteredIdsOnly() {
        assertTrue(service.known("badge_unread"));
        assertTrue(service.known("badge_pages"));
        assertFalse(service.known("badge_other"));
        assertFalse(service.known(null));
    }

    @Test
    void query_unknownOrNullProject_returnsNull() {
        assertNull(service.query("badge_other", 1L));
        assertNull(service.query("badge_unread", null));
    }

    @Test
    void query_unread_mapsCountAndLabel() {
        when(commentRepository.countUnresolvedByProject(9L)).thenReturn(4L);
        Map<String, Object> row = service.query("badge_unread", 9L);
        assertEquals(4L, row.get("cnt"));
        assertEquals("未读", row.get("label"));
        verify(pageRepository, never()).countByProject(anyLong());
    }

    @Test
    void query_pages_mapsCountAndLabel() {
        when(pageRepository.countByProject(9L)).thenReturn(7L);
        Map<String, Object> row = service.query("badge_pages", 9L);
        assertEquals(7L, row.get("cnt"));
        assertEquals("页", row.get("label"));
    }

    @Test
    void query_repositoryFailure_returnsNull() {
        when(commentRepository.countUnresolvedByProject(anyLong())).thenThrow(new RuntimeException("db down"));
        assertNull(service.query("badge_unread", 1L));
    }
}
