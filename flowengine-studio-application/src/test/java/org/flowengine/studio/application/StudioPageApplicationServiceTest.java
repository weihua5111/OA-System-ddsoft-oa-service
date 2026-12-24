package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Studio 页面应用服务单测
 * <p>
 * 覆盖三类口径：
 * <ul>
 *   <li>新建页面时的默认名称（默认文案的真相源在后端）；</li>
 *   <li>列表接口按需带回「首页 content」（清单 A1：不带参数时行为不变，只给排序第一页补 content）；</li>
 *   <li>写路径精准失效预览包缓存（清单 D2：不再 allEntries 全清）。</li>
 * </ul>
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

    @Mock
    private StudioPreviewCacheInvalidator previewCacheInvalidator;

    @Mock
    private StudioProjectRepository projectRepository;

    @Mock
    private StudioCanvasRepository canvasRepository;

    @Mock
    private StudioCollabRepository collabRepository;

    private StudioPageApplicationService service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("1001");
        service = new StudioPageApplicationService(pageRepository, eventRepository, variableRepository,
                accessGuard, previewCacheInvalidator, projectRepository, canvasRepository, collabRepository);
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

    /** A1：不带参数时保持原行为 —— 列表不含任何 content，也不多查一次库 */
    @Test
    void listWithoutFlagDoesNotLoadContent() {
        StudioPage first = new StudioPage().setId(1L).setProjectId(55L);
        StudioPage second = new StudioPage().setId(2L).setProjectId(55L);
        when(pageRepository.selectListByProject(55L)).thenReturn(List.of(first, second));

        List<StudioPage> pages = service.selectListByProject(55L);

        assertEquals(2, pages.size());
        assertNull(pages.get(0).getContent());
        verify(pageRepository, never()).selectContentById(anyLong());
    }

    /** A1：withFirstContent=true 时只给排序第一页补 content，其余页仍不带 */
    @Test
    void listWithFlagLoadsOnlyFirstPageContent() {
        StudioPage first = new StudioPage().setId(1L).setProjectId(55L);
        StudioPage second = new StudioPage().setId(2L).setProjectId(55L);
        when(pageRepository.selectListByProject(55L)).thenReturn(List.of(first, second));
        when(pageRepository.selectContentById(1L)).thenReturn("{\"nodes\":[]}");

        List<StudioPage> pages = service.selectListByProject(55L, true);

        assertEquals("{\"nodes\":[]}", pages.get(0).getContent());
        assertNull(pages.get(1).getContent());
        // 只读第一页的大字段，不读第二页
        verify(pageRepository, never()).selectContentById(2L);
    }

    /** A1：空项目不触发多余查询 */
    @Test
    void listWithFlagOnEmptyProjectSkipsContentQuery() {
        when(pageRepository.selectListByProject(55L)).thenReturn(List.of());

        assertEquals(0, service.selectListByProject(55L, true).size());
        verify(pageRepository, never()).selectContentById(anyLong());
    }

    /** D2：保存页面只失效该页所属项目，不再 allEntries 全清 */
    @Test
    void updateEvictsOnlyItsOwnProject() {
        StudioPage exist = new StudioPage().setId(7L).setProjectId(55L).setRevision(3);
        when(pageRepository.selectById(7L)).thenReturn(exist);
        when(pageRepository.updateWithRevision(any())).thenReturn(1);

        StudioPage patch = new StudioPage().setId(7L).setRevision(3).setContent("{}");
        assertEquals(4, service.update(patch));

        verify(previewCacheInvalidator).evictProject(55L);
    }

    /** D3：排序保存改成「一次批量取回 + 一次批量校验 + 一次批量写」 */
    @Test
    void updateSortOrdersUsesBatchReadAndBatchWrite() {
        when(pageRepository.selectProjectIdsByIds(any())).thenReturn(Map.of(1L, 55L, 2L, 55L));

        service.updateSortOrders(List.of(
                Map.of("id", "1", "sortOrder", "2"),
                Map.of("id", "2", "sortOrder", "1")));

        // 项目去重后只校验一次
        verify(accessGuard).assertProjectsAccessible(any());
        verify(pageRepository).updateSortOrders(any());
        // 不再逐条 selectById（会顺带把 content 读回来）
        verify(pageRepository, never()).selectById(anyLong());
        verify(previewCacheInvalidator).evictProject(55L);
    }
}
