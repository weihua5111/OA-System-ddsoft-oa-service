package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.service.impl.FePartnerIntegrationServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIntegration;
import org.flowengine.partner.domain.query.FePartnerIntegrationQuery;
import org.flowengine.partner.domain.repository.FePartnerIntegrationRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 外部集成应用服务契约口径测试（契约 05 卷 §5.9 专项族 integration / 附录 A.100.19，真源 demo/integration.ts）。
 * 20261116-chenweihua：钉住列表 status 派生（connected/degraded/disconnected/paused）、分页归一、
 * sync 不存在/已暂停守卫、成功累加 SYNC_BATCH(32) + lastSyncAt + 文案、乐观锁冲突文案（update==0 防并发删除）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerIntegrationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FePartnerIntegrationRepository integrationRepo = mock(FePartnerIntegrationRepository.class);
    private final FePartnerIntegrationServiceImpl service = new FePartnerIntegrationServiceImpl(integrationRepo);

    @Test
    void 列表_status派生四态() {
        FePartnerIntegration connected = it(9231L, "ERP", true, 100L, 0L);
        // degraded 须 failCount<3 且成功率<0.95（fail>=3 会先判 disconnected）：20 次同步失败 2 次 → 0.9
        FePartnerIntegration degraded = it(9233L, "税务", true, 20L, 2L);
        // disconnected 优先级高于 degraded：fail>=3 即断开，即便成功率也<0.95（20 次失败 5 次 → 0.75）
        FePartnerIntegration disconnected = it(9236L, "WMS", true, 20L, 5L);
        FePartnerIntegration paused = it(9235L, "CRM", false, 100L, 0L);
        when(integrationRepo.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(connected, degraded, disconnected, paused), 4L, 1, 10));
        PageResult<FePartnerIntegration> result = service.pageIntegration(1, 10, null);
        assertEquals("connected", result.getRows().get(0).getStatus());
        assertEquals("degraded", result.getRows().get(1).getStatus());
        assertEquals("disconnected", result.getRows().get(2).getStatus());
        assertEquals("paused", result.getRows().get(3).getStatus());
    }

    @Test
    void 分页_归一与默认query() {
        when(integrationRepo.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.of(List.of(), 0L, 1, 10));
        service.pageIntegration(0, 0, null);
        verify(integrationRepo).selectPage(eq(1), eq(10), any(FePartnerIntegrationQuery.class));
        service.pageIntegration(2, 9999, new FePartnerIntegrationQuery());
        verify(integrationRepo).selectPage(eq(2), eq(500), any(FePartnerIntegrationQuery.class));
    }

    @Test
    void sync_不存在守卫() {
        assertEquals("集成接口不存在",
                assertThrows(ServiceException.class, () -> service.sync(null)).getMessage());
        when(integrationRepo.selectById(999L)).thenReturn(null);
        assertEquals("集成接口不存在",
                assertThrows(ServiceException.class, () -> service.sync(999L)).getMessage());
    }

    @Test
    void sync_已暂停守卫() {
        FePartnerIntegration paused = it(9235L, "CRM 客户中心", false, 3410L, 21L);
        when(integrationRepo.selectById(9235L)).thenReturn(paused);
        assertEquals("CRM 客户中心 已暂停，请先开启后再同步",
                assertThrows(ServiceException.class, () -> service.sync(9235L)).getMessage());
    }

    @Test
    void sync_成功累加与文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FePartnerIntegration erp = it(9231L, "ERP 财务核算系统", true, 8642L, 12L);
            when(integrationRepo.selectById(9231L)).thenReturn(erp);
            when(integrationRepo.update(any())).thenReturn(1);
            String msg = service.sync(9231L);
            assertEquals("ERP 财务核算系统 同步完成：32 条成功", msg);
            assertEquals(8674L, erp.getSyncCount().longValue(), "syncCount += 32");
            assertNotNull(erp.getLastSyncAt());
            assertTrue(erp.getLastSyncAt().matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}"), "lastSyncAt yyyy-MM-dd HH:mm");
            assertEquals("tester", erp.getUpdateBy());
        }
    }

    @Test
    void sync_冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FePartnerIntegration erp = it(9231L, "ERP", true, 100L, 0L);
            when(integrationRepo.selectById(9231L)).thenReturn(erp);
            when(integrationRepo.update(any())).thenReturn(0);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.sync(9231L)).getMessage());
        }
    }

    // ==================== 测试辅助 ====================

    private static FePartnerIntegration it(Long id, String name, boolean enabled, Long syncCount, Long failCount) {
        return new FePartnerIntegration().setId(id).setName(name).setEnabled(enabled)
                .setSyncCount(syncCount).setFailCount(failCount).setStatus("connected");
    }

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
