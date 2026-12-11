package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.infrastructure.sys.mapper.SysRoleMapper;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link SysUserRepositoryAdapter} 第六批新增方法的委托契约测试
 * （SubmitPostProcess/ProcessInfo 注入端口化）。
 *
 * <p>钉死：findUserDetailById(String) 与 findByLoginName(Long) 各自绑定自己的
 * Mapper SQL（与 findByUserId(Long) 的 selectByUserId 刻意不同口径）、
 * 未命中返回 null、类型转换异常不吞（调用方按迁移前口径捕获降级）、全字段映射不漂移。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysUserRepositoryAdapter 委托契约（第六批）")
@Tag("dev")
class SysUserRepositoryAdapterBatch6Test {

    @Mock
    private SysUserMapper sysUserMapper;

    @Mock
    private SysRoleMapper sysRoleMapper;

    @InjectMocks
    private SysUserRepositoryAdapter adapter;

    private static SysUserPO fullPo() {
        SysUserPO po = new SysUserPO();
        po.setUserId(1001L);
        po.setDeptId(200L);
        po.setUserName("zhangsan");
        po.setNickName("张三");
        po.setAvatar(5L);
        po.setEmail("z@example.com");
        po.setPhonenumber("13800000000");
        po.setSex("0");
        po.setPostId(3L);
        po.setPostName("经理");
        po.setDepartmentName("研发部");
        po.setDelFlag("0");
        return po;
    }

    @Test
    @DisplayName("findUserDetailById：单参原样转交 selectUserDetailById(String)，全字段映射不漂移")
    void 用户详情字符串查询薄委托() {
        when(sysUserMapper.selectUserDetailById("1001")).thenReturn(fullPo());

        SysUser user = adapter.findUserDetailById("1001");

        assertThat(user.getUserId()).isEqualTo(1001L);
        assertThat(user.getDeptId()).isEqualTo(200L);
        assertThat(user.getUserName()).isEqualTo("zhangsan");
        assertThat(user.getNickName()).isEqualTo("张三");
        assertThat(user.getAvatar()).isEqualTo(5L);
        assertThat(user.getEmail()).isEqualTo("z@example.com");
        assertThat(user.getPhonenumber()).isEqualTo("13800000000");
        assertThat(user.getSex()).isEqualTo("0");
        assertThat(user.getPostId()).isEqualTo(3L);
        assertThat(user.getPostName()).isEqualTo("经理");
        assertThat(user.getDepartmentName()).isEqualTo("研发部");
        assertThat(user.getDelFlag()).isEqualTo("0");
        verify(sysUserMapper).selectUserDetailById("1001");
        verifyNoMoreInteractions(sysUserMapper);
    }

    @Test
    @DisplayName("findUserDetailById：未命中返回 null；数据库异常原样上抛（调用方捕获降级）")
    void 用户详情null与异常() {
        when(sysUserMapper.selectUserDetailById("admin")).thenReturn(null);
        assertThat(adapter.findUserDetailById("admin")).isNull();

        when(sysUserMapper.selectUserDetailById("abc")).thenThrow(new RuntimeException("invalid input syntax"));
        assertThatThrownBy(() -> adapter.findUserDetailById("abc"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("invalid input syntax");
    }

    @Test
    @DisplayName("findByLoginName：单参原样转交 selectByLoginName(Long)，未命中返回 null，异常不吞")
    void 登录名查询薄委托() {
        when(sysUserMapper.selectByLoginName(1001L)).thenReturn(fullPo());

        SysUser user = adapter.findByLoginName(1001L);

        assertThat(user.getUserId()).isEqualTo(1001L);
        assertThat(user.getNickName()).isEqualTo("张三");
        verify(sysUserMapper).selectByLoginName(1001L);
        verifyNoMoreInteractions(sysUserMapper);

        when(sysUserMapper.selectByLoginName(9999L)).thenReturn(null);
        assertThat(adapter.findByLoginName(9999L)).isNull();

        when(sysUserMapper.selectByLoginName(8888L)).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.findByLoginName(8888L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}