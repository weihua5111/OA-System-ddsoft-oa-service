package org.flowengine.workflow.config.facade;

import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysUserPostMapper;
import org.flowengine.system.service.ISysUserService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.SysUserRelationMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.SysUserRelationPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SysUserFacadeAdapter 行为锁定（wfapi1 归位 infrastructure 前先写先绿）。
 *
 * <p>锁点：批量校验的数字过滤、上下级取首条、发起人取 starter 列、
 * 姓名→手机号兜底链、异常兜底空值口径。
 * getUsersByPositionId 只锁守卫分支——其 LambdaQueryWrapper 构造依赖
 * MyBatis-Plus TableInfo 运行时缓存，纯单测环境不可达（生产路径不受本次归位影响）。
 * 归位后包名一字不改，本测试随类迁往 infra 复验。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SysUserFacadeAdapter 用户解析")
@Tag("dev")
class SysUserFacadeAdapterLockTest {

    @Mock
    private ISysUserService sysUserService;
    @Mock
    private SysUserPostMapper sysUserPostMapper;
    @Mock
    private InstInfoMapper instInfoMapper;
    @Mock
    private SysUserRelationMapper sysUserRelationMapper;

    @InjectMocks
    private SysUserFacadeAdapter adapter;

    private static SysUserVo user(Long id, Long deptId) {
        SysUserVo vo = new SysUserVo();
        vo.setUserId(id);
        vo.setDeptId(deptId);
        return vo;
    }

    private static SysUserRelationPO relation(Long parentId) {
        SysUserRelationPO po = new SysUserRelationPO();
        po.setParentUserId(parentId);
        return po;
    }

    @Test
    @DisplayName("validateAndGetUsers 过滤非数字后批量查询，全非法时不查库")
    void 批量校验数字过滤() {
        assertThat(adapter.validateAndGetUsers(null)).isEmpty();
        assertThat(adapter.validateAndGetUsers(List.of())).isEmpty();
        assertThat(adapter.validateAndGetUsers(Arrays.asList("abc", " "))).isEmpty();
        verifyNoInteractions(sysUserService);

        when(sysUserService.selectUserByIds(List.of(1L, 2L), null))
                .thenReturn(List.of(user(1L, null), user(2L, null)));
        assertThat(adapter.validateAndGetUsers(Arrays.asList("1", "x", "2"))).containsExactly("1", "2");
        verify(sysUserService).selectUserByIds(List.of(1L, 2L), null);
    }

    @Test
    @DisplayName("getLeaderId 取首条 parentUserId，空列表/异常/非数字返回 null")
    void 上下级取首条() {
        assertThat(adapter.getLeaderId(null)).isNull();
        assertThat(adapter.getLeaderId("abc")).isNull();

        when(sysUserRelationMapper.selectByUserId(7L))
                .thenReturn(List.of(relation(100L), relation(200L)));
        assertThat(adapter.getLeaderId("7")).isEqualTo("100");

        when(sysUserRelationMapper.selectByUserId(7L)).thenReturn(List.of());
        assertThat(adapter.getLeaderId("7")).isNull();

        when(sysUserRelationMapper.selectByUserId(7L)).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.getLeaderId("7")).isNull();
    }

    @Test
    @DisplayName("getFlowStarterByInstId 返回 starter 列，实例不存在/异常返回 null")
    void 发起人取starter() {
        assertThat(adapter.getFlowStarterByInstId(" ")).isNull();
        verifyNoInteractions(instInfoMapper);

        InstInfoPO info = new InstInfoPO();
        info.setStarter("u9");
        when(instInfoMapper.selectByInstId("i1")).thenReturn(info);
        assertThat(adapter.getFlowStarterByInstId("i1")).isEqualTo("u9");

        when(instInfoMapper.selectByInstId("i1")).thenReturn(null);
        assertThat(adapter.getFlowStarterByInstId("i1")).isNull();

        when(instInfoMapper.selectByInstId("i1")).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.getFlowStarterByInstId("i1")).isNull();
    }

    @Test
    @DisplayName("userExists 按主键查询判存在，异常兜底 false")
    void 用户存在性() {
        assertThat(adapter.userExists("abc")).isFalse();
        when(sysUserService.selectUserById(7L)).thenReturn(user(7L, null));
        assertThat(adapter.userExists("7")).isTrue();
        when(sysUserService.selectUserById(7L)).thenReturn(null);
        assertThat(adapter.userExists("7")).isFalse();
        when(sysUserService.selectUserById(7L)).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.userExists("7")).isFalse();
    }

    @Test
    @DisplayName("getUsersByName 用户名优先，未命中走手机号，手机号异常被忽略")
    void 姓名解析兜底链() {
        when(sysUserService.selectUserByUserName("张三")).thenReturn(user(7L, null));
        assertThat(adapter.getUsersByName("张三")).containsExactly("7");

        when(sysUserService.selectUserByUserName("13800000000")).thenReturn(null);
        when(sysUserService.selectUserByPhonenumber("13800000000")).thenReturn(user(8L, null));
        assertThat(adapter.getUsersByName("13800000000")).containsExactly("8");

        when(sysUserService.selectUserByUserName("unknown")).thenReturn(null);
        when(sysUserService.selectUserByPhonenumber("unknown")).thenThrow(new RuntimeException("no column"));
        assertThat(adapter.getUsersByName("unknown")).isEmpty();
    }

    @Test
    @DisplayName("getUserDeptId 返回部门字符串，用户/部门缺失返回 null")
    void 用户部门解析() {
        when(sysUserService.selectUserById(7L)).thenReturn(user(7L, 100L));
        assertThat(adapter.getUserDeptId("7")).isEqualTo("100");
        when(sysUserService.selectUserById(7L)).thenReturn(user(7L, null));
        assertThat(adapter.getUserDeptId("7")).isNull();
        when(sysUserService.selectUserById(7L)).thenReturn(null);
        assertThat(adapter.getUserDeptId("7")).isNull();
    }

    @Test
    @DisplayName("getUsersByPositionId 空白/非数字守卫返回空集合")
    void 岗位用户守卫() {
        assertThat(adapter.getUsersByPositionId(null)).isEmpty();
        assertThat(adapter.getUsersByPositionId(" ")).isEmpty();
        assertThat(adapter.getUsersByPositionId("abc")).isEmpty();
        verifyNoInteractions(sysUserPostMapper);
    }
}