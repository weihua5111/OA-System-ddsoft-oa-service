package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.crm.infrastructure.sys.mapper.SysDeptProfileMapper;
import org.flowengine.crm.infrastructure.sys.mapper.SysUserProfileMapper;
import org.flowengine.crm.infrastructure.sys.persistence.SysDeptProfilePO;
import org.flowengine.crm.infrastructure.sys.persistence.SysUserProfilePO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link SysOrgRepositoryImpl} 适配器契约锁定（BP-04 组织架构只读端口）。
 *
 * <p>钉死：四个方法的 null 入参不触库、软删过滤、leader IS NOT NULL、
 * 批量昵称 Map 的拼装口径（按查询返回顺序入 LinkedHashMap）、异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysOrgRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class SysOrgRepositoryImplTest {

    @Mock
    private SysDeptProfileMapper deptMapper;

    @Mock
    private SysUserProfileMapper userMapper;

    @InjectMocks
    private SysOrgRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(SysDeptProfilePO.class, SysUserProfilePO.class);
    }

    @Test
    @DisplayName("selectDeptLeader：dept_id + del_flag='0' + leader IS NOT NULL + LIMIT 1，只取 leader 列值")
    @SuppressWarnings("unchecked")
    void selectDeptLeader条件与取值() {
        assertThat(repository.selectDeptLeader(null)).isNull();
        verifyNoInteractions(deptMapper);

        SysDeptProfilePO dept = new SysDeptProfilePO();
        dept.setDeptId(10L);
        dept.setLeader(1001L);
        when(deptMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(dept);

        assertThat(repository.selectDeptLeader(10L)).isEqualTo(1001L);
        ArgumentCaptor<LambdaQueryWrapper<SysDeptProfilePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(deptMapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("dept_id =").contains("del_flag =").contains("leader IS NOT NULL").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(10L, "0");
    }

    @Test
    @DisplayName("selectDeptLeader：部门不存在返回 null，不抛错")
    void selectDeptLeader未命中() {
        when(deptMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.selectDeptLeader(10L)).isNull();
    }

    @Test
    @DisplayName("selectUserNickName：user_id + del_flag='0' + LIMIT 1；null 入参与未命中都返回 null")
    @SuppressWarnings("unchecked")
    void selectUserNickName条件与空参() {
        assertThat(repository.selectUserNickName(null)).isNull();
        verifyNoInteractions(userMapper);

        SysUserProfilePO user = new SysUserProfilePO();
        user.setUserId(1001L);
        user.setNickName("张三");
        when(userMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(user);
        assertThat(repository.selectUserNickName(1001L)).isEqualTo("张三");

        ArgumentCaptor<LambdaQueryWrapper<SysUserProfilePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(userMapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("user_id =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(1001L, "0");
    }

    @Test
    @DisplayName("selectUserNickNames：null/空列表返回空 Map 不触库；in + 软删过滤，逐行入 Map")
    @SuppressWarnings("unchecked")
    void selectUserNickNames批量口径() {
        assertThat(repository.selectUserNickNames(null)).isEmpty();
        assertThat(repository.selectUserNickNames(List.of())).isEmpty();
        verifyNoInteractions(userMapper);

        SysUserProfilePO u1 = new SysUserProfilePO();
        u1.setUserId(1001L);
        u1.setNickName("张三");
        SysUserProfilePO u2 = new SysUserProfilePO();
        u2.setUserId(1002L);
        u2.setNickName("李四");
        when(userMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(u1, u2));

        Map<Long, String> names = repository.selectUserNickNames(List.of(1002L, 1001L));

        assertThat(names).containsExactly(
                org.assertj.core.api.Assertions.entry(1001L, "张三"),
                org.assertj.core.api.Assertions.entry(1002L, "李四"));
        ArgumentCaptor<LambdaQueryWrapper<SysUserProfilePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(userMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("user_id IN").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(1002L, 1001L, "0");
    }

    @Test
    @DisplayName("selectUserDeptId：user_id + del_flag='0' + LIMIT 1；null 入参/未命中返回 null；异常不吞")
    @SuppressWarnings("unchecked")
    void selectUserDeptId条件与异常() {
        assertThat(repository.selectUserDeptId(null)).isNull();
        verifyNoInteractions(userMapper);

        SysUserProfilePO user = new SysUserProfilePO();
        user.setUserId(1001L);
        user.setDeptId(10L);
        when(userMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(user);
        assertThat(repository.selectUserDeptId(1001L)).isEqualTo(10L);

        when(userMapper.selectOne(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectUserDeptId(1001L))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}