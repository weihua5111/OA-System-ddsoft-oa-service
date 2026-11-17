package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.impl.FeTenderProjectServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.view.ProjectDetail;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.model.TenderMilestone;
import org.flowengine.partner.procurement.domain.query.FeTenderProjectQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 招标项目应用服务契约口径测试（契约 06 卷 §6.5.1/§6.5.3）。
 * 20261117-chenweihua：钉住详情聚合（项目+标段+公告+里程碑）、未找到文案、CRUD 外壳、分页归一。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderProjectServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderNoticeRepository noticeRepo = mock(FeTenderNoticeRepository.class);
    private final FeTenderProjectServiceImpl service =
            new FeTenderProjectServiceImpl(projectRepo, lotRepo, noticeRepo);

    // ==================== ① 详情聚合 ====================

    @Test
    void 详情_未找到文案() {
        assertEquals("项目不存在",
                assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
    }

    @Test
    void 详情_一次拉全四块() {
        FeTenderProject project = new FeTenderProject().setId(95001L).setCode("ZB20260001").setName("办公设备采购");
        project.setMilestones(ProcurementJsonText.writeList(Arrays.asList(
                new TenderMilestone().setKey("publish").setLabel("公告发布").setDone(true))));
        when(projectRepo.selectById(95001L)).thenReturn(project);
        when(lotRepo.selectByProjectId(95001L)).thenReturn(Arrays.asList(new FeTenderLot().setId(95101L)));
        when(noticeRepo.selectByProjectId(95001L)).thenReturn(Arrays.asList(new FeTenderNotice().setId(95201L)));

        ProjectDetail detail = service.detail(95001L);
        assertEquals("ZB20260001", detail.getProject().getCode());
        assertEquals(1, detail.getLots().size());
        assertEquals(1, detail.getNotices().size());
        assertEquals(1, detail.getMilestones().size());
        assertEquals("公告发布", detail.getMilestones().get(0).getLabel());
        assertTrue(detail.getMilestones().get(0).getDone());
    }

    // ==================== ② 主档 CRUD ====================

    @Test
    void 创建修改_外壳文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("项目数据不能为空",
                    assertThrows(ServiceException.class, () -> service.createProject(null)).getMessage());
            assertEquals("项目数据不能为空",
                    assertThrows(ServiceException.class, () -> service.updateProject(null)).getMessage());
            assertEquals("项目数据不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.updateProject(new FeTenderProject())).getMessage());
        }
    }

    @Test
    void 创建_审计列与回id() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            when(projectRepo.insert(any(FeTenderProject.class))).thenAnswer(invocation -> {
                FeTenderProject entity = invocation.getArgument(0);
                entity.setId(95001L);
                return 1;
            });
            FeTenderProject entity = new FeTenderProject().setName("某项目");
            Long id = service.createProject(entity);
            assertEquals(95001L, id);
            assertEquals("tester", entity.getCreateBy());
        }
    }

    @Test
    void 删除_空列表不落库() {
        service.deleteProject(null);
        service.deleteProject(List.of());
        verify(projectRepo, org.mockito.Mockito.never()).deleteByIds(any());
    }

    // ==================== ③ 分页归一 ====================

    @Test
    void 分页_归一与上限() {
        when(projectRepo.selectPage(anyInt(), anyInt(), any(FeTenderProjectQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        service.pageProject(0, 0, null);
        verify(projectRepo).selectPage(eq(1), eq(10), any(FeTenderProjectQuery.class));
        service.pageProject(2, 9999, null);
        verify(projectRepo).selectPage(eq(2), eq(500), any(FeTenderProjectQuery.class));
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }
}