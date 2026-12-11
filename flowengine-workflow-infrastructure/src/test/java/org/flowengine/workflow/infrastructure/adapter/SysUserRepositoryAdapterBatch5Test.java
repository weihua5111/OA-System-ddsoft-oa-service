package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.sys.mapper.SysRoleMapper;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link SysUserRepositoryAdapter} 第五批新增方法的委托契约测试
 * （ProcessDefinitionApplicationService 发起权限 post/role 匹配端口化）。
 *
 * <p>钉死薄委托：post 走 SysUserMapper、role 走 SysRoleMapper（与 findRoleNamesByUserId 同路径），
 * 返回值原样透传（含 null），两 Mapper 互不串用。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysUserRepositoryAdapter 委托契约（第五批）")
@Tag("dev")
class SysUserRepositoryAdapterBatch5Test {

    @Mock
    private SysUserMapper sysUserMapper;

    @Mock
    private SysRoleMapper sysRoleMapper;

    @InjectMocks
    private SysUserRepositoryAdapter adapter;

    @Test
    @DisplayName("findPostIdsByUserId：selectPostIdsByUserId 原样转交，结果不加工")
    void findPostIdsByUserId薄委托() {
        when(sysUserMapper.selectPostIdsByUserId(1L)).thenReturn(List.of(3L, 4L));

        assertThat(adapter.findPostIdsByUserId(1L)).containsExactly(3L, 4L);

        verify(sysUserMapper).selectPostIdsByUserId(1L);
        verifyNoMoreInteractions(sysUserMapper);
        verifyNoInteractions(sysRoleMapper);
    }

    @Test
    @DisplayName("findPostIdsByUserId：Mapper 返回 null 时原样返回 null（过滤由调用方承载）")
    void findPostIdsByUserId_null原样透传() {
        when(sysUserMapper.selectPostIdsByUserId(1L)).thenReturn(null);

        assertThat(adapter.findPostIdsByUserId(1L)).isNull();
    }

    @Test
    @DisplayName("findRoleIdsByUserId：SysRoleMapper.selectRoleIdsByUserId 原样转交")
    void findRoleIdsByUserId薄委托() {
        when(sysRoleMapper.selectRoleIdsByUserId(1L)).thenReturn(List.of(5L));

        assertThat(adapter.findRoleIdsByUserId(1L)).containsExactly(5L);

        verify(sysRoleMapper).selectRoleIdsByUserId(1L);
        verifyNoMoreInteractions(sysRoleMapper);
        verifyNoInteractions(sysUserMapper);
    }

    @Test
    @DisplayName("findRoleIdsByUserId：Mapper 返回 null 时原样返回 null")
    void findRoleIdsByUserId_null原样透传() {
        when(sysRoleMapper.selectRoleIdsByUserId(1L)).thenReturn(null);

        assertThat(adapter.findRoleIdsByUserId(1L)).isNull();
    }
}