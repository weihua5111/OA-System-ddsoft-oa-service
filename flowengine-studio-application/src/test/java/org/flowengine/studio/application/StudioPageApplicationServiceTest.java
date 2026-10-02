package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

/**
 * Studio 页面应用服务单测
 * <p>
 * 只覆盖新建页面时的名称口径：默认名由服务端兜底，前端不必自己拼一个再发过来。
 * 名称是用户可见文案，一旦前后端各留一份定义，后端改了前端不会跟。
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioPageApplicationServiceTest {

    @Mock
    private StudioPageRepository pageRepository;

    @Mock
    private StudioEventRepository eventRepository;

    @Mock
    private StudioVariableRepository variableRepository;

    @Mock
    private StudioAccessGuard accessGuard;

    private StudioPageApplicationService service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("1001");
        service = new StudioPageApplicationService(pageRepository, eventRepository, variableRepository, accessGuard);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    @Test
    void insertFallsBackToDefaultNameWhenBlank() {
        StudioPage page = new StudioPage().setProjectId(55L).setPageName("   ");

        service.insert(page);

        assertEquals("页面 1", page.getPageName());
        verify(pageRepository).insert(page);
    }

    @Test
    void insertKeepsProvidedName() {
        StudioPage page = new StudioPage().setProjectId(55L).setPageName("首页");

        service.insert(page);

        assertEquals("首页", page.getPageName());
        verify(pageRepository).insert(page);
    }

    @Test
    void insertRejectsOverlongName() {
        String overlong = "页".repeat(201);
        StudioPage page = new StudioPage().setProjectId(55L).setPageName(overlong);

        assertThrows(ServiceException.class, () -> service.insert(page));
    }

    @Test
    void insertRejectsMissingProject() {
        StudioPage page = new StudioPage().setPageName("首页");

        assertThrows(ServiceException.class, () -> service.insert(page));
    }
}
