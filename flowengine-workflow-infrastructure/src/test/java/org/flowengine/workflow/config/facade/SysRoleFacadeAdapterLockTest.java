package org.flowengine.workflow.config.facade;

import org.flowengine.system.mapper.SysUserRoleMapper;
import org.flowengine.system.service.ISysRoleService;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SysRoleFacadeAdapter 行为锁定（wfapi1 归位 infrastructure 前先写先绿）。
 *
 * <p>锁点：角色/步骤签字用户解析的守卫、distinct、user_type 过滤与去重集合、
 * 异常兜底空集合。归位后包名一字不改，本测试随类迁往 infra 复验。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysRoleFacadeAdapter 角色与签字用户解析")
@Tag("dev")
class SysRoleFacadeAdapterLockTest {

    @Mock
    private ISysRoleService sysRoleService;
    @Mock
    private SysUserRoleMapper sysUserRoleMapper;
    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @InjectMocks
    private SysRoleFacadeAdapter adapter;

    private static StepSignUserPO sign(String userId, Integer userType) {
        StepSignUserPO po = new StepSignUserPO();
        po.setUserId(userId);
        po.setUserType(userType);
        return po;
    }

    @Test
    @DisplayName("getUsersByRoleId 空白/非数字守卫，正常路径 Long→String")
    void 角色用户解析() {
        assertThat(adapter.getUsersByRoleId(null)).isEmpty();
        assertThat(adapter.getUsersByRoleId(" ")).isEmpty();
        assertThat(adapter.getUsersByRoleId("abc")).isEmpty();
        verifyNoInteractions(sysUserRoleMapper);

        when(sysUserRoleMapper.selectUserIdsByRoleId(5L)).thenReturn(List.of(1L, 2L));
        assertThat(adapter.getUsersByRoleId("5")).containsExactly("1", "2");
    }

    @Test
    @DisplayName("getUsersByRoleId 异常兜底空集合")
    void 角色用户异常兜底() {
        when(sysUserRoleMapper.selectUserIdsByRoleId(5L)).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.getUsersByRoleId("5")).isEmpty();
    }

    @Test
    @DisplayName("getStepSignUserIds 守卫 + null 过滤 + distinct 保序")
    void 签字用户解析() {
        assertThat(adapter.getStepSignUserIds(null, "s")).isEmpty();
        assertThat(adapter.getStepSignUserIds("i", " ")).isEmpty();
        verifyNoInteractions(stepSignUserMapper);

        when(stepSignUserMapper.selectByInstIdAndStepId("i", "s"))
                .thenReturn(Arrays.asList(sign("u1", 1), sign(null, 1), sign("u2", 2), sign("u1", 2)));
        assertThat(adapter.getStepSignUserIds("i", "s")).containsExactly("u1", "u2");
    }

    @Test
    @DisplayName("getStepSignUserIdsByType 走 userType 精确查询，userType 为 null 时守卫")
    void 按类型签字用户() {
        assertThat(adapter.getStepSignUserIdsByType("i", "s", null)).isEmpty();
        verifyNoInteractions(stepSignUserMapper);

        when(stepSignUserMapper.selectByInstIdAndStepIdAndUserType("i", "s", 2))
                .thenReturn(List.of(sign("u2", 2), sign("u2", 2)));
        assertThat(adapter.getStepSignUserIdsByType("i", "s", 2)).containsExactly("u2");
    }

    @Test
    @DisplayName("getStepSignUserTypes 返回去重 userType 集合，异常兜底空集合")
    void 签字用户类型集合() {
        when(stepSignUserMapper.selectByInstIdAndStepId("i", "s"))
                .thenReturn(Arrays.asList(sign("u1", 1), sign("u2", 2), sign("u3", 1), sign("u4", null)));
        assertThat(adapter.getStepSignUserTypes("i", "s")).containsExactlyInAnyOrder(1, 2);

        when(stepSignUserMapper.selectByInstIdAndStepId("i", "s")).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.getStepSignUserTypes("i", "s")).isEmpty();
    }
}