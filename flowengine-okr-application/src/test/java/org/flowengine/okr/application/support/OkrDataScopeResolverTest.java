package org.flowengine.okr.application.support;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.OkrDeptScopeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 数据权限<b>解析</b>测试（方案 §4 M10）。
 *
 * <p>20261010-chenweihua：与 {@code OkrDataScopeFilterTest}（值对象语义）、
 * {@code OkrDataScopeWiringTest}（服务是否接线）分工不同——
 * 本类只测「当前登录人 → 过滤条件」这一步翻译，
 * 尤其测那些从接口表现上看不出错、但口径已经偏了的分支。
 *
 * <p>20261106-chenweihua：补超管分支用例。此前 DEPT 档位对超管同样按部门收窄，
 * 超管打开 OKR 台账看到的是「自己部门那一小块」，验收时表现为列表近乎为空；
 * 而同构的 reservation 域早已显式放行。这条分支必须有用例钉住，
 * 否则下一次「统一收口数据权限」的重构很容易把它又抹掉。
 *
 * <p>用 {@code mockStatic(LoginHelper)} 而不是真实登录上下文：
 * 与 Sa-Token / Redis 解耦，且能把「拿不到会话」这种状态显式造出来。
 */
@Tag("dev")
@DisplayName("OKR 数据权限解析")
class OkrDataScopeResolverTest {

    private static final Long SUPER_ADMIN_USER_ID = 1L;
    private static final Long NORMAL_USER_ID = 7L;
    private static final Long MY_DEPT = 100L;

    private MockedStatic<LoginHelper> loginHelper;
    private OkrDataScopeResolver resolver;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        // 部门树桩：本部门 + 两个下级
        OkrDeptScopeRepository deptScopeRepository = new OkrDeptScopeRepository() {
            @Override
            public List<Long> resolveDeptIds(Long deptId) {
                return deptId == null ? List.of() : List.of(deptId, 101L, 102L);
            }

            @Override
            public Map<Long, String> mapNames(Collection<Long> deptIds) {
                return Map.of();
            }
        };
        resolver = new OkrDataScopeResolver(deptScopeRepository);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private void asNormalUser() {
        loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(false);
        loginHelper.when(LoginHelper::getUserId).thenReturn(NORMAL_USER_ID);
        loginHelper.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
    }

    private void asSuperAdmin() {
        loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(true);
        loginHelper.when(LoginHelper::getUserId).thenReturn(SUPER_ADMIN_USER_ID);
        loginHelper.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
    }

    /** 免登 / 定时任务：Sa-Token 取不到会话时是抛异常，不是返回 null */
    private void withoutLoginContext() {
        loginHelper.when(LoginHelper::isSuperAdmin).thenThrow(new IllegalStateException("未登录"));
        loginHelper.when(LoginHelper::getUserId).thenThrow(new IllegalStateException("未登录"));
        loginHelper.when(LoginHelper::getDeptId).thenThrow(new IllegalStateException("未登录"));
    }

    @Nested
    @Tag("dev")
    @DisplayName("DEPT 档位")
    class DeptScope {

        @Test
        @Tag("dev")
        @DisplayName("普通用户：本部门及下级")
        void shouldResolveOwnDeptTree() {
            asNormalUser();

            OkrDataScopeFilter filter = resolver.resolve(OkrDataScopeEnum.DEPT);

            assertFalse(filter.unlimited(), "普通用户不能拿到全公司口径");
            assertTrue(filter.filterByDept(), "普通用户必须按部门过滤");
            assertTrue(!filter.deniesAll());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 超管：显式放行全量（台账/验收口径）")
        void superAdminShouldSeeAll() {
            asSuperAdmin();

            OkrDataScopeFilter filter = resolver.resolve(OkrDataScopeEnum.DEPT);

            assertTrue(filter.unlimited(), "超管在 DEPT 档位应放行，否则台账只剩自己部门那一块");
            assertFalse(filter.deniesAll());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 放行只认超管：拿不到部门不等于全量（禁止 fail-open 兜底）")
        void missingDeptMustDenyNotAllow() {
            loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(false);
            loginHelper.when(LoginHelper::getUserId).thenReturn(NORMAL_USER_ID);
            loginHelper.when(LoginHelper::getDeptId).thenReturn(null);

            OkrDataScopeFilter filter = resolver.resolve(OkrDataScopeEnum.DEPT);

            assertTrue(filter.deniesAll(),
                    "账号未分配部门是真实可达状态，必须落成空结果，不能退化成 ALL");
            assertFalse(filter.unlimited());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 无登录上下文：按最严处理，查不到数据而不是查到全部")
        void noSessionMustDenyNotAllow() {
            withoutLoginContext();

            OkrDataScopeFilter filter = resolver.resolve(OkrDataScopeEnum.DEPT);

            assertTrue(filter.deniesAll(), "免登链路被误用时宁可看到空列表，也不能看到越权数据");
            assertFalse(filter.unlimited());
        }

        @Test
        @Tag("dev")
        @DisplayName("档位为 null 时回落 DEPT（不给隐式全放行）")
        void nullScopeShouldFallBackToDept() {
            asNormalUser();

            OkrDataScopeFilter filter = resolver.resolve(null);

            assertFalse(filter.unlimited(), "null 不能被判成全放行");
            assertTrue(filter.filterByDept());
        }

        @Test
        @Tag("dev")
        @DisplayName("resolveDefault 与 DEPT 同口径")
        void defaultShouldMatchDept() {
            asNormalUser();

            assertTrue(resolver.resolveDefault().filterByDept());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("SELF / ALL 档位")
    class OtherScopes {

        @Test
        @Tag("dev")
        @DisplayName("🔴 超管走 SELF 仍按本人收窄（「我的目标」与权限无关）")
        void selfScopeShouldNotExpandForSuperAdmin() {
            asSuperAdmin();

            OkrDataScopeFilter filter = resolver.resolve(OkrDataScopeEnum.SELF);

            assertFalse(filter.unlimited(), "把超管的「我的目标」放大成全量，等于让入口决定可见范围");
            assertTrue(filter.filterByUser());
        }

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位显式请求才给全量")
        void explicitAllShouldBeUnlimited() {
            asNormalUser();

            assertTrue(resolver.resolve(OkrDataScopeEnum.ALL).unlimited());
            assertNull(resolver.applierPublic().narrowDeptIds(null, null),
                    "ALL 档位下 narrowDeptIds 保留调用方的「不限」语义");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 无登录上下文走 SELF：userId 为空即 deniesAll")
        void selfScopeWithoutSessionShouldDeny() {
            withoutLoginContext();

            OkrDataScopeFilter filter = resolver.resolve(OkrDataScopeEnum.SELF);

            assertTrue(filter.deniesAll());
            assertFalse(filter.filterByUser(), "userId 为 null 时不能声称「按本人过滤」");
        }
    }
}
