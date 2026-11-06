package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.domain.entity.FeCrmCampaignLog;
import org.flowengine.crm.domain.repository.FeCrmCampaignLogRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua（审计 C-2）：活动日志删除的归属判定改走统一守卫。
 *
 * <p>活动日志的列表**不参与**数据范围收敛（它是活动详情页的页签，可见性跟着活动走），
 * 但删除始终是单人动作 —— 「只有发布人能删自己那条」这条规则本身是对的，
 * 错在它此前的写法：{@code current != null && !current.equals(creatorId)}。
 * 取不到登录人时整个条件为假，**没有身份依据也能删**；越权尝试也不留痕。
 * 这组用例钉的就是改完之后：正路（发布人 / 超管）照样通，
 * 越权与无身份都 403，并且同部门不能互删。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CampaignLogRemoveGuardTest {

    private static final Long LOG_ID = 9100L;
    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;

    @Mock
    private FeCrmCampaignLogRepository logRepository;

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

    private CampaignLogApplicationService service() {
        return new CampaignLogApplicationService(logRepository, null);
    }

    private static FeCrmCampaignLog log(Long creatorId, Long deptId) {
        FeCrmCampaignLog entity = new FeCrmCampaignLog();
        entity.setId(LOG_ID);
        entity.setCreatorId(creatorId);
        entity.setDeptId(deptId);
        return entity;
    }

    @Test
    void 删别人发布的日志_403() {
        when(logRepository.selectById(LOG_ID)).thenReturn(log(OTHER, MY_DEPT));
        asLogin(false, ME, MY_DEPT, () -> {
            ServiceException ex = assertThrows(ServiceException.class, () -> service().remove(LOG_ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该活动日志", ex.getMessage());
        });
    }

    @Test
    void 同部门也不能互删_活动日志只认发布人() {
        // 这条是本对象的特殊口径：表里有 dept_id，但守卫的部门放行位必须传 null，
        // 否则「复盘的原始记录」会被同部门任何人删掉。
        when(logRepository.selectById(LOG_ID)).thenReturn(log(OTHER, MY_DEPT));
        asLogin(false, ME, MY_DEPT, () -> assertThrows(ServiceException.class, () -> service().remove(LOG_ID)));
    }

    @Test
    void 取不到登录人时不再静默放行() {
        when(logRepository.selectById(LOG_ID)).thenReturn(log(OTHER, MY_DEPT));
        asLogin(false, null, null, () -> {
            ServiceException ex = assertThrows(ServiceException.class, () -> service().remove(LOG_ID));
            assertEquals(403, ex.getCode());
        });
        verify(logRepository, never()).deleteById(LOG_ID);
    }

    @Test
    void 发布人删自己的日志_放行() {
        when(logRepository.selectById(LOG_ID)).thenReturn(log(ME, MY_DEPT));
        when(logRepository.deleteById(LOG_ID)).thenReturn(1);
        asLogin(false, ME, MY_DEPT, () -> service().remove(LOG_ID));
        verify(logRepository).deleteById(LOG_ID);
    }

    @Test
    void 超管可删() {
        when(logRepository.selectById(LOG_ID)).thenReturn(log(OTHER, MY_DEPT));
        when(logRepository.deleteById(LOG_ID)).thenReturn(1);
        asLogin(true, ME, MY_DEPT, () -> service().remove(LOG_ID));
        verify(logRepository).deleteById(LOG_ID);
    }

    @Test
    void 日志不存在时报的是不存在而不是越权() {
        when(logRepository.selectById(LOG_ID)).thenReturn(null);
        asLogin(false, ME, MY_DEPT, () -> {
            ServiceException ex = assertThrows(ServiceException.class, () -> service().remove(LOG_ID));
            assertEquals("活动日志不存在或已删除", ex.getMessage());
        });
    }
}
