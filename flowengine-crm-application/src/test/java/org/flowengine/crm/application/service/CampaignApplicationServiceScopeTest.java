package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCampaign;
import org.flowengine.crm.domain.query.CampaignQuery;
import org.flowengine.crm.domain.repository.FeCrmCampaignRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua（审计 C-1 / C-2）：营销活动的数据范围接线与越权收口。
 *
 * <p>此前活动列表用的是服务内手写的 {@code withOwnerScope}：只看「是不是超管」，
 * <b>完全不读 scope</b> —— 契约 §2.2 的五档（我的 / 公海 / 下属 / 我协作的 / 全部）
 * 在活动列表上等于不存在，而且和已接解析器的客户 / 商机 / 订单域是两套口径。
 * 这里钉三件事：换成统一解析器之后 ① 默认仍按人收敛（老行为不能退），
 * ② scope 五档真的生效，③ 超管不再靠「特判」而是靠 scope=all。
 *
 * <p>另一半是单条越权：列表收敛之后，按 id 的详情 / 修改 / 删除必须同样收口，
 * 否则缝只是从「看得见改得动」挪到「看不见但照样改得动」。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CampaignApplicationServiceScopeTest {

    private static final Long CAMPAIGN_ID = 6001L;
    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    @Mock
    private FeCrmCampaignRepository campaignRepository;

    /**
     * 用「默认应答」而不是逐方法打桩：解析器的不同分支读登录态的哪几个字段并不一致
     * （all 不读人、subordinate 不读人、mine 不读部门），逐方法打桩会被 STRICT_STUBS
     * 报「多余的桩」，而用例本身不该关心解析器内部读了哪几个字段。
     */
    private static void asLogin(boolean superAdmin, Long userId, Long deptId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            String method = invocation.getMethod().getName();
            switch (method) {
                case "isSuperAdmin":
                    return superAdmin;
                case "getUserId":
                    return userId;
                case "getDeptId":
                    return deptId;
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    private static void asUser(Long userId, Long deptId, Runnable action) {
        asLogin(false, userId, deptId, action);
    }

    private static void asSuperAdmin(Runnable action) {
        asLogin(true, ME, MY_DEPT, action);
    }

    private static FeCrmCampaign campaign(Long ownerId, Long deptId) {
        FeCrmCampaign campaign = new FeCrmCampaign();
        campaign.setId(CAMPAIGN_ID);
        campaign.setOwnerId(ownerId);
        campaign.setDeptId(deptId);
        return campaign;
    }

    /** 跑一次 page() 并返回仓储实际收到的条件 */
    private CampaignQuery capturePageQuery(CampaignQuery input) {
        when(campaignRepository.selectPage(anyInt(), anyInt(), any(CampaignQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        new CampaignApplicationService(campaignRepository).page(1, 10, input);
        ArgumentCaptor<CampaignQuery> captor = ArgumentCaptor.forClass(CampaignQuery.class);
        verify(campaignRepository).selectPage(eq(1), eq(10), captor.capture());
        return captor.getValue();
    }

    @Test
    void 不传scope时按本人收敛_与改造前行为一致() {
        CampaignQuery input = new CampaignQuery();
        asUser(ME, MY_DEPT, () -> assertEquals(ME, capturePageQuery(input).getOwnerId()));
    }

    @Test
    void scope全部_超管不收敛() {
        CampaignQuery input = new CampaignQuery();
        input.setScope("all");
        asSuperAdmin(() -> assertNull(capturePageQuery(input).getOwnerId()));
    }

    @Test
    void scope全部_非超管降级为我的() {
        CampaignQuery input = new CampaignQuery();
        input.setScope("all");
        asUser(ME, MY_DEPT, () -> assertEquals(ME, capturePageQuery(input).getOwnerId()));
    }

    @Test
    void scope下属_按部门收敛而不是按人() {
        CampaignQuery input = new CampaignQuery();
        input.setScope("subordinate");
        asUser(ME, MY_DEPT, () -> {
            CampaignQuery captured = capturePageQuery(input);
            assertNull(captured.getOwnerId(), "下属档不能按人过滤，否则变成只看自己");
            assertEquals(MY_DEPT, captured.getDeptId());
        });
    }

    @Test
    void 契约外的scope也按我的处理() {
        CampaignQuery input = new CampaignQuery();
        input.setScope("everything");
        asUser(ME, MY_DEPT, () -> assertEquals(ME, capturePageQuery(input).getOwnerId()));
    }

    @Test
    void 显式传负责人时不被口径覆盖() {
        CampaignQuery input = new CampaignQuery();
        input.setOwnerId(OTHER);
        asUser(ME, MY_DEPT, () -> assertEquals(OTHER, capturePageQuery(input).getOwnerId()));
    }

    @Test
    void 不传条件也不空指针() {
        asUser(ME, MY_DEPT, () -> assertEquals(ME, capturePageQuery(null).getOwnerId()));
    }

    @Test
    void 下拉列表也走同一口径() {
        CampaignQuery input = new CampaignQuery();
        when(campaignRepository.selectList(any(CampaignQuery.class))).thenReturn(List.of());
        asUser(ME, MY_DEPT, () -> {
            new CampaignApplicationService(campaignRepository).list(input);
            assertEquals(ME, input.getOwnerId(), "下拉与列表必须同一口径，否则下拉能选到别人的活动");
        });
    }

    @Test
    void 读别人的活动_403() {
        when(campaignRepository.selectById(CAMPAIGN_ID)).thenReturn(campaign(OTHER, OTHER_DEPT));
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> new CampaignApplicationService(campaignRepository).detail(CAMPAIGN_ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该营销活动", ex.getMessage());
        });
    }

    @Test
    void 同部门的活动_放行() {
        // 解析器的 subordinate/collaborated 降级为本部门可见，守卫口径必须一致，
        // 否则「列表点得进、详情 403」
        when(campaignRepository.selectById(CAMPAIGN_ID)).thenReturn(campaign(OTHER, MY_DEPT));
        asUser(ME, MY_DEPT, () -> new CampaignApplicationService(campaignRepository).detail(CAMPAIGN_ID));
    }

    @Test
    void 读自己的活动_放行() {
        when(campaignRepository.selectById(CAMPAIGN_ID)).thenReturn(campaign(ME, OTHER_DEPT));
        asUser(ME, MY_DEPT, () -> new CampaignApplicationService(campaignRepository).detail(CAMPAIGN_ID));
    }
}
