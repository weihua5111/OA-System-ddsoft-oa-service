package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmResourceScope;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 资源域数据范围契约（20261128-chenweihua）：
 * ①superadmin 不过滤（null 表示全量）；
 * ②普通用户可见集 = 我本人 ∪ 我作为 owner/admin 的项目成员；
 * ③越界 userId 维护容量/请假必须 403，而不是静默放行——
 *   这是「拿到 pm:resource:* 就能读写全员工时」的收敛点。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmResourceScopeTest {

    private static final Long ME = 7L;

    @Mock
    private PmMemberRepository memberRepository;

    private PmResourceScope scope;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PmMember.class);
    }

    @BeforeEach
    void setUp() {
        scope = new PmResourceScope(memberRepository);
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(ME);
        loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private PmMember member(Long projectId, Long userId, String role) {
        PmMember m = new PmMember();
        m.setProjectId(projectId);
        m.setUserId(userId);
        m.setRoleCode(role);
        return m;
    }

    @Test
    void superAdminSeesEveryone() {
        loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(true);
        assertNull(scope.visibleUserIds(), "superadmin 返回 null 表示不过滤");
    }

    @Test
    void managedProjectMembersAreVisible() {
        // 第一次查询：我作为 owner/admin 的项目
        when(memberRepository.selectList(any()))
                .thenReturn(List.of(member(100L, ME, "owner")))
                .thenReturn(List.of(member(100L, ME, "owner"), member(100L, 8L, "member")));

        Set<Long> visible = scope.visibleUserIds();
        assertTrue(visible.contains(ME));
        assertTrue(visible.contains(8L));
        assertEquals(2, visible.size());
    }

    @Test
    void outsiderRejected() {
        when(memberRepository.selectList(any())).thenReturn(List.of(member(100L, ME, "owner")));

        ServiceException ex = assertThrows(ServiceException.class, () -> scope.requireUser(99L));
        assertTrue(ex.getMessage().contains("无权维护"));
    }

    @Test
    void selfAlwaysAllowed() {
        when(memberRepository.selectList(any())).thenReturn(List.of());
        scope.requireUser(ME);
    }

    @Test
    void batchRequestRejectsOutsider() {
        when(memberRepository.selectList(any())).thenReturn(List.of(member(100L, ME, "owner")));

        assertThrows(ServiceException.class, () -> scope.filterRequested(List.of(ME, 99L)));
        assertEquals(List.of(ME), scope.filterRequested(List.of(ME)));
    }
}
