package org.flowengine.domain.model.role.aggregate;

import org.flowengine.domain.model.role.value.DataScope;
import org.flowengine.domain.model.role.value.RoleStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 角色聚合根测试，重点是数据范围判定 validateDataScope。
 *
 * <p>为什么优先测它：flowengine-domain 是被 36 个模块依赖的共享内核，
 * 实测 12108 行主代码零测试；而 validateDataScope 是数据权限的领域判据，
 * 与工作清单 T2.2（业务域数据权限接线）直接相关，改错会影响所有依赖方。
 *
 * <p>按 ADR-0006 §5：不起 Spring、不连库。
 *
 * <p><b>本测试锁住现状，不掩盖缺口</b>：DataScope 有 6 个值，
 * 而 validateDataScope 只处理 ALL / CUSTOM / SELF / DEPT_AND_CHILDREN 四个，
 * DEPT 与 DEPT_OR_SELF 落到末尾 return false。下方 UnhandledScopes 用例
 * 显式锁住这一行为并标注为待裁决缺口——是否应支持这两种范围属业务决策，
 * 不在补测任务里擅自改判定逻辑。
 */
@Tag("local")
@DisplayName("Role 聚合根")
class RoleTest {

    private Role role(DataScope scope, Set<Long> deptIds) {
        Role r = new Role();
        r.setId(1L);
        r.setRoleKey("test");
        r.setStatus(RoleStatus.NORMAL);
        r.setDataScope(scope);
        r.setDeptIds(deptIds);
        r.setVersion(0L);
        return r;
    }

    @Nested
    @DisplayName("数据范围判定")
    class DataScopeValidation {

        @Test
        void nullTargetDept_shouldDeny() {
            assertThat(role(DataScope.ALL, Set.of()).validateDataScope(null)).isFalse();
        }

        @Test
        void allScope_shouldAllowAnyDept() {
            Role r = role(DataScope.ALL, Set.of());
            assertThat(r.validateDataScope(1L)).isTrue();
            assertThat(r.validateDataScope(999L)).isTrue();
        }

        @Test
        void customScope_shouldAllowOnlyListedDepts() {
            Role r = role(DataScope.CUSTOM, Set.of(10L, 20L));
            assertThat(r.validateDataScope(10L)).isTrue();
            assertThat(r.validateDataScope(20L)).isTrue();
            assertThat(r.validateDataScope(30L)).isFalse();
        }

        @Test
        void deptAndChildren_shouldAllowOnlyListedDepts() {
            // 注意：实现只查 deptIds 是否包含目标，并未真的展开下级部门树。
            // 下级展开由调用方负责，这里锁住聚合根本身的判据。
            Role r = role(DataScope.DEPT_AND_CHILDREN, Set.of(10L));
            assertThat(r.validateDataScope(10L)).isTrue();
            assertThat(r.validateDataScope(11L)).isFalse();
        }

        @Test
        void selfScope_currentlyAllowsAnyDept() {
            // 现状：SELF 分支无条件 return true，不校验目标部门。
            // 语义上「仅本人」是否应放行任意部门属业务裁决，此处只锁现状。
            Role r = role(DataScope.SELF, Set.of());
            assertThat(r.validateDataScope(1L)).isTrue();
            assertThat(r.validateDataScope(999L)).isTrue();
        }

        @Test
        void nullDataScope_shouldDeny() {
            Role r = role(null, Set.of(10L));
            assertThat(r.validateDataScope(10L)).isFalse();
        }
    }

    @Nested
    @DisplayName("未处理的两种范围（已知缺口，锁现状待裁决）")
    class UnhandledScopes {

        @Test
        void deptScope_currentlyDeniesEverything() {
            // DataScope.DEPT 存在但 validateDataScope 无对应分支 → 落 return false。
            // 即使 deptIds 含目标部门也拒绝。这是缺口不是预期，需主人裁决后另批修。
            Role r = role(DataScope.DEPT, Set.of(10L));
            assertThat(r.validateDataScope(10L)).isFalse();
        }

        @Test
        void deptOrSelfScope_currentlyDeniesEverything() {
            Role r = role(DataScope.DEPT_OR_SELF, Set.of(10L));
            assertThat(r.validateDataScope(10L)).isFalse();
        }
    }

    @Nested
    @DisplayName("菜单与部门授权")
    class Grants {

        @Test
        void grantSingleMenu_shouldAddAndBumpVersion() {
            Role r = role(DataScope.ALL, Set.of());
            r.grantMenus(5L, "op");
            assertThat(r.getMenuIds()).containsExactly(5L);
            assertThat(r.getVersion()).isEqualTo(1L);
        }

        @Test
        void grantNullMenu_shouldBeNoOp() {
            Role r = role(DataScope.ALL, Set.of());
            r.grantMenus((Long) null, "op");
            assertThat(r.getMenuIds()).isEmpty();
            assertThat(r.getVersion()).isZero();
        }

        @Test
        void grantEmptySet_shouldBeNoOp() {
            Role r = role(DataScope.ALL, Set.of());
            r.grantMenus(Set.of(), "op");
            assertThat(r.getVersion()).isZero();
        }

        @Test
        void revokeMenu_shouldRemove() {
            Role r = role(DataScope.ALL, Set.of());
            r.grantMenus(Set.of(1L, 2L), "op");
            r.revokeMenus(1L, "op");
            assertThat(r.getMenuIds()).containsExactly(2L);
        }

        @Test
        void clearMenus_shouldEmptyAll() {
            Role r = role(DataScope.ALL, Set.of());
            r.grantMenus(Set.of(1L, 2L), "op");
            r.clearMenus("op");
            assertThat(r.getMenuIds()).isEmpty();
        }

        @Test
        void grantAndRevokeDepts_shouldMaintainSet() {
            // 必须用可变集合：grantDepts 内部是 this.deptIds.addAll(...)，
            // 传 Set.of() 会 UnsupportedOperationException。生产代码默认初始化
            // 的就是 HashSet，这里如实还原该前提（setter 接受不可变集合属另一处
            // 健壮性缺口，不在补测任务里改生产行为）。
            Role r = role(DataScope.CUSTOM, new java.util.HashSet<>());
            r.grantDepts(Set.of(10L, 20L), "op");
            assertThat(r.getDeptIds()).containsExactlyInAnyOrder(10L, 20L);
            r.revokeDepts(10L, "op");
            assertThat(r.getDeptIds()).containsExactly(20L);
        }
    }

    @Nested
    @DisplayName("启用禁用守卫")
    class StatusGuards {

        @Test
        void disable_fromNormal_shouldDisable() {
            Role r = role(DataScope.ALL, Set.of());
            r.disable("op");
            assertThat(r.getStatus()).isEqualTo(RoleStatus.DISABLED);
            assertThat(r.isEnabled()).isFalse();
            assertThat(r.getVersion()).isEqualTo(1L);
        }

        @Test
        void disable_alreadyDisabled_shouldBeNoOp() {
            Role r = role(DataScope.ALL, Set.of());
            r.setStatus(RoleStatus.DISABLED);
            r.disable("op");
            assertThat(r.getVersion()).isZero();
        }

        @Test
        void enable_fromDisabled_shouldNormalize() {
            Role r = role(DataScope.ALL, Set.of());
            r.setStatus(RoleStatus.DISABLED);
            r.enable("op");
            assertThat(r.getStatus()).isEqualTo(RoleStatus.NORMAL);
            assertThat(r.isEnabled()).isTrue();
        }

        @Test
        void enable_alreadyNormal_shouldBeNoOp() {
            Role r = role(DataScope.ALL, Set.of());
            r.enable("op");
            assertThat(r.getVersion()).isZero();
        }
    }
}
