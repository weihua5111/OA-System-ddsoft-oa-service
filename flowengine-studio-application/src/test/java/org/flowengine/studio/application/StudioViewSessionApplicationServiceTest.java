package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioViewSession;
import org.flowengine.studio.domain.repository.StudioViewSessionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * Studio 视口会话应用服务单测
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioViewSessionApplicationServiceTest {

    @Mock
    private StudioViewSessionRepository repo;

    private StudioViewSessionApplicationService service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(1001L);
        service = new StudioViewSessionApplicationService(repo, mock(StudioPageApplicationService.class));
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    @Test
    void selectReturnsSavedSession() {
        StudioViewSession saved = new StudioViewSession()
                .setViewX(BigDecimal.valueOf(120)).setViewY(BigDecimal.valueOf(-80))
                .setViewZoom(BigDecimal.valueOf(1.5));
        when(repo.selectByUserProjectPage(1001L, 55L, 88L)).thenReturn(saved);

        StudioViewSession result = service.select(55L, 88L);

        assertEquals(BigDecimal.valueOf(120), result.getViewX());
        assertEquals(BigDecimal.valueOf(-80), result.getViewY());
        assertEquals(BigDecimal.valueOf(1.5), result.getViewZoom());
    }

    @Test
    void selectReturnsDefaultWhenAbsent() {
        when(repo.selectByUserProjectPage(1001L, 55L, 88L)).thenReturn(null);

        StudioViewSession result = service.select(55L, 88L);

        assertEquals(BigDecimal.ZERO, result.getViewX());
        assertEquals(BigDecimal.ZERO, result.getViewY());
        assertEquals(BigDecimal.ONE, result.getViewZoom());
        assertEquals(1001L, result.getUserId());
        assertEquals(55L, result.getProjectId());
        assertEquals(88L, result.getPageId());
    }

    @Test
    void selectRejectsNullIds() {
        assertThrows(ServiceException.class, () -> service.select(null, 88L));
        assertThrows(ServiceException.class, () -> service.select(55L, null));
    }

    @Test
    void saveUpsertsSession() {
        service.save(55L, 88L, BigDecimal.valueOf(10), BigDecimal.valueOf(20), BigDecimal.valueOf(1.25));

        verify(repo).upsert(argThat(s ->
                s.getUserId() == 1001L && s.getProjectId() == 55L && s.getPageId() == 88L
                        && BigDecimal.valueOf(10).compareTo(s.getViewX()) == 0
                        && BigDecimal.valueOf(20).compareTo(s.getViewY()) == 0
                        && BigDecimal.valueOf(1.25).compareTo(s.getViewZoom()) == 0));
    }

    @Test
    void saveDefaultsNullCoordinatesToZero() {
        service.save(55L, 88L, null, null, BigDecimal.ONE);

        verify(repo).upsert(argThat(s ->
                BigDecimal.ZERO.compareTo(s.getViewX()) == 0
                        && BigDecimal.ZERO.compareTo(s.getViewY()) == 0));
    }

    @Test
    void saveRejectsNonPositiveZoom() {
        assertThrows(ServiceException.class,
                () -> service.save(55L, 88L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ServiceException.class,
                () -> service.save(55L, 88L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.valueOf(-1)));
        verify(repo, never()).upsert(any());
    }

    @Test
    void saveRejectsExtremeZoom() {
        // 值域 [0.01, 100]，越界拒绝，避免 DB NUMERIC 溢出
        assertThrows(ServiceException.class,
                () -> service.save(55L, 88L, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("0.001")));
        assertThrows(ServiceException.class,
                () -> service.save(55L, 88L, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("1000")));
        verify(repo, never()).upsert(any());
    }

    @Test
    void saveRejectsOutOfRangeCoordinate() {
        assertThrows(ServiceException.class,
                () -> service.save(55L, 88L, new BigDecimal("100000000000"), BigDecimal.ZERO, BigDecimal.ONE));
        assertThrows(ServiceException.class,
                () -> service.save(55L, 88L, BigDecimal.ZERO, new BigDecimal("-100000000000"), BigDecimal.ONE));
        verify(repo, never()).upsert(any());
    }

    @Test
    void saveRejectsNullProjectOrPage() {
        assertThrows(ServiceException.class,
                () -> service.save(null, 88L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE));
        assertThrows(ServiceException.class,
                () -> service.save(55L, null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE));
        verify(repo, never()).upsert(any());
    }
}