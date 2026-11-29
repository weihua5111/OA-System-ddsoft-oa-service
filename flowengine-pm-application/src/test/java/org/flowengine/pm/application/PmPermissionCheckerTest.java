package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 项目级权限判定契约（20261128-chenweihua）：
 * ①三档可见性：私有/保密项目内容仅成员可读，公开项目全员可读；
 * ②角色权限点：guest 只有 view，写权限点必须被拒；
 * ③角色快照缓存：同一项目重复判定不重复查成员表（原实现每次 3 次查询）；
 * ④配置损坏时失败关闭（拒绝），不能因为配置脏数据升级为越权。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmPermissionCheckerTest {

    private static final Long PROJECT_ID = 100L;
    private static final Long USER_ID = 7L;

    private static final String CONFIG_JSON = """
            {"workflow":{"task":{"statuses":[],"transitions":[]}},
             "roles":[{"code":"guest","name":"只读访客","perms":["view"]},
                      {"code":"member","name":"成员","perms":["view","task:edit"]}]}
            """;

    @Mock
    private PmProjectRepository projectRepository;

    @Mock
    private PmMemberRepository memberRepository;

    private PmPermissionChecker checker;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PmProject.class);
        TableInfoHelper.initTableInfo(assistant, PmMember.class);
    }

    @BeforeEach
    void setUp() {
        checker = new PmPermissionChecker(projectRepository, memberRepository);
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(USER_ID);
        loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private PmProject project(String visibility) {
        PmProject p = new PmProject();
        p.setId(PROJECT_ID);
        p.setVisibility(visibility);
        p.setStatus("active");
        p.setConfigJson(CONFIG_JSON);
        return p;
    }

    private PmMember member(String roleCode) {
        PmMember m = new PmMember();
        m.setId(1L);
        m.setProjectId(PROJECT_ID);
        m.setUserId(USER_ID);
        m.setRoleCode(roleCode);
        return m;
    }

    @Test
    void privateProjectRejectsNonMemberContent() {
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(project("private"));
        when(memberRepository.selectList(any())).thenReturn(List.of());

        ServiceException ex = assertThrows(ServiceException.class, () -> checker.requireView(PROJECT_ID));
        assertTrue(ex.getMessage().contains("无权访问"), "非成员读私有项目必须给 403 语义");
    }

    @Test
    void secretProjectRejectsNonMemberContent() {
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(project("secret"));
        when(memberRepository.selectList(any())).thenReturn(List.of());

        assertThrows(ServiceException.class, () -> checker.requireView(PROJECT_ID));
    }

    @Test
    void publicProjectAllowsNonMemberContent() {
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(project("public"));
        when(memberRepository.selectList(any())).thenReturn(List.of());

        checker.requireView(PROJECT_ID);
    }

    @Test
    void guestRoleCannotWrite() {
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(project("public"));
        when(projectRepository.selectList(any())).thenReturn(List.of(project("public")));
        when(memberRepository.selectList(any())).thenReturn(List.of(member("guest")));

        assertTrue(checker.hasPerm(PROJECT_ID, "view"));
        assertFalse(checker.hasPerm(PROJECT_ID, "task:edit"));
        assertThrows(ServiceException.class, () -> checker.require(PROJECT_ID, "task:edit"));
    }

    @Test
    void memberRoleCanWrite() {
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(project("public"));
        when(projectRepository.selectList(any())).thenReturn(List.of(project("public")));
        when(memberRepository.selectList(any())).thenReturn(List.of(member("member")));

        assertTrue(checker.hasPerm(PROJECT_ID, "task:edit"));
    }

    @Test
    void roleSnapshotIsCachedWithinTtl() {
        PmProject p = project("public");
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(p);
        when(projectRepository.selectList(any())).thenReturn(List.of(p));
        when(memberRepository.selectList(any())).thenReturn(List.of(member("member")));

        checker.hasPerm(PROJECT_ID, "task:edit");
        checker.hasPerm(PROJECT_ID, "task:edit");
        checker.hasPerm(PROJECT_ID, "view");

        // 三次判定只查一次成员表：这是「千项目列表页 3N 次 SQL」的关键收敛点
        verify(memberRepository, times(1)).selectList(any());
    }

    @Test
    void evictForcesRefresh() {
        PmProject p = project("public");
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(p);
        when(projectRepository.selectList(any())).thenReturn(List.of(p));
        when(memberRepository.selectList(any())).thenReturn(List.of(member("member")));

        checker.hasPerm(PROJECT_ID, "view");
        checker.evict(PROJECT_ID);
        checker.hasPerm(PROJECT_ID, "view");

        verify(memberRepository, times(2)).selectList(any());
    }

    @Test
    void brokenConfigFailsClosed() {
        PmProject broken = project("public");
        broken.setConfigJson("{not-json}");
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(broken);
        when(projectRepository.selectList(any())).thenReturn(List.of(broken));
        when(memberRepository.selectList(any())).thenReturn(List.of(member("member")));

        assertFalse(checker.hasPerm(PROJECT_ID, "task:edit"), "配置损坏时必须拒绝，不能放行");
    }

    @Test
    void capabilitiesExposeRoleAndPerms() {
        PmProject p = project("private");
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(p);
        when(projectRepository.selectList(any())).thenReturn(List.of(p));
        when(memberRepository.selectList(any())).thenReturn(List.of(member("guest")));

        Map<String, Object> caps = checker.capabilities(PROJECT_ID);
        assertEquals("guest", caps.get("role"));
        assertEquals("private", caps.get("visibility"));
        assertEquals(true, caps.get("contentVisible"));
        assertEquals(true, caps.get("writable"));
        assertTrue(((List<?>) caps.get("perms")).contains("view"));
    }

    @Test
    void archivedProjectIsReadOnly() {
        PmProject archived = project("public");
        archived.setStatus("archived");
        when(projectRepository.selectById(PROJECT_ID)).thenReturn(archived);

        assertThrows(ServiceException.class, () -> checker.requireWritable(PROJECT_ID));
    }

    @Test
    void superAdminBypassesEveryCheck() {
        loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(true);
        when(projectRepository.selectById(eq(PROJECT_ID))).thenReturn(project("secret"));

        assertTrue(checker.hasPerm(PROJECT_ID, "anything:at:all"));
        checker.requireView(PROJECT_ID);
    }
}
