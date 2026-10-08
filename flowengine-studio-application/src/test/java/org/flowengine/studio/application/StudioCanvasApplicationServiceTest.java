package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioFolderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Studio 画布应用服务单测
 * <p>
 * 覆盖 20261008-chenweihua 新增的 selectMaxCanvasRevision（preview-bundle ETag 画布维度）：
 * 空项目必须报错、无画布记录返回 0（ETag 兜底）、有记录返回最大修订号、权限校验必须执行。
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioCanvasApplicationServiceTest {

    @Mock
    private StudioCanvasRepository studioCanvasRepository;

    @Mock
    private StudioFolderRepository studioFolderRepository;

    @Mock
    private StudioAccessGuard studioAccessGuard;

    @InjectMocks
    private StudioCanvasApplicationService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("1");
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    @Test
    void selectMaxCanvasRevision_nullProjectId_throw() {
        assertThrows(ServiceException.class, () -> service.selectMaxCanvasRevision(null));
    }

    @Test
    void selectMaxCanvasRevision_noCanvasRecords_returnZero() {
        when(studioCanvasRepository.selectMaxRevisionByProject(1001L)).thenReturn(null);
        assertEquals(0, service.selectMaxCanvasRevision(1001L));
        verify(studioAccessGuard).assertProjectAccessible(1001L);
    }

    @Test
    void selectMaxCanvasRevision_hasRecords_returnMaxRevision() {
        when(studioCanvasRepository.selectMaxRevisionByProject(1001L)).thenReturn(9);
        assertEquals(9, service.selectMaxCanvasRevision(1001L));
        verify(studioAccessGuard).assertProjectAccessible(1001L);
    }
}