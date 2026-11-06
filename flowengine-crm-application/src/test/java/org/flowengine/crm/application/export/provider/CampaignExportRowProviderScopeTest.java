package org.flowengine.crm.application.export.provider;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CampaignQuery;
import org.flowengine.crm.domain.repository.FeCrmCampaignRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua（审计 C-3）：营销活动导出取数的数据范围接线。
 *
 * <p>这个 Provider 原先 import 了 {@code CrmDataScopeResolver} 却一次没调 ——
 * 「打算接、接到一半停了」的痕迹。页面收敛而导出全量，等于把别人名下的活动
 * 整份写进 xlsx 让人带走，泄漏面比页面越界大一个数量级，所以单独钉一条。
 *
 * <p>用例钉的是「导出的收敛结果与列表页同源同参」：同一个 scope 进来，
 * 仓储收到的 ownerId 必须和 {@code CampaignApplicationService} 那边一致。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CampaignExportRowProviderScopeTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    @Mock
    private FeCrmCampaignRepository campaignRepository;

    private static void asUser(Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            switch (invocation.getMethod().getName()) {
                case "isSuperAdmin":
                    return false;
                case "getUserId":
                    return ME;
                case "getDeptId":
                    return MY_DEPT;
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    private CampaignQuery captureQuery(CampaignQuery input) {
        when(campaignRepository.selectPage(anyInt(), anyInt(), any(CampaignQuery.class)))
                .thenReturn(PageResult.empty(1, 1000));
        new CampaignExportRowProvider(campaignRepository).loadPage(input, 1, 1000);
        ArgumentCaptor<CampaignQuery> captor = ArgumentCaptor.forClass(CampaignQuery.class);
        verify(campaignRepository).selectPage(eq(1), eq(1000), captor.capture());
        return captor.getValue();
    }

    @Test
    void 导出与列表同样按人收敛() {
        CampaignQuery input = new CampaignQuery();
        asUser(() -> assertEquals(ME, captureQuery(input).getOwnerId()));
    }

    @Test
    void 导出的全部档_超管不收敛() {
        CampaignQuery input = new CampaignQuery();
        input.setScope("all");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            switch (invocation.getMethod().getName()) {
                case "isSuperAdmin":
                    return true;
                case "getUserId":
                    return ME;
                case "getDeptId":
                    return MY_DEPT;
                default:
                    return null;
            }
        })) {
            assertNull(captureQuery(input).getOwnerId());
        }
    }

    @Test
    void 显式筛选条件不被口径清掉() {
        CampaignQuery input = new CampaignQuery();
        input.setOwnerId(999L);
        asUser(() -> assertEquals(Long.valueOf(999L), captureQuery(input).getOwnerId()));
    }
}
