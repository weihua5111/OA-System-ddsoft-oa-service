package org.flowengine.domain.model.tenant.aggregate;

import org.flowengine.domain.model.tenant.value.TenantPlan;
import org.flowengine.domain.model.tenant.value.TenantStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 租户聚合根不变量测试。
 *
 * <p>为什么优先测它：flowengine-domain 是被 36 个模块依赖的共享内核，
 * 实测 12108 行主代码零测试。Tenant 是其中少数真有业务规则的聚合
 * （套餐升降级 ordinal 校验、续期日期校验、状态迁移守卫），
 * 改错它会影响所有依赖方，回归价值最高。
 *
 * <p>按 ADR-0006 §5：不起 Spring、不连库，纯 JUnit5 + AssertJ。
 *
 * <p>version 必须显式设置：基类 updateAggregate 里是 {@code this.version++}，
 * version 为 null 会 NPE。这是被测代码的既有前提，测试如实反映。
 */
@Tag("local")
@DisplayName("Tenant 聚合根不变量")
class TenantTest {

    private Tenant tenant(TenantPlan plan, TenantStatus status) {
        Tenant t = new Tenant();
        t.setId(1L);
        t.setTenantCode("T001");
        t.setPlan(plan);
        t.setStatus(status);
        t.setVersion(0L);
        t.setExpireDate(LocalDateTime.now().plusDays(30));
        return t;
    }

    @Nested
    @DisplayName("套餐升级")
    class Upgrade {

        @Test
        void nullTarget_shouldThrowIllegalArgument() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.upgrade(null, "op"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("目标套餐不能为空");
        }

        @Test
        void samePlan_shouldThrowIllegalState() {
            Tenant t = tenant(TenantPlan.STANDARD, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.upgrade(TenantPlan.STANDARD, "op"))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(t.getPlan()).isEqualTo(TenantPlan.STANDARD);
            assertThat(t.getVersion()).isZero();
        }

        @Test
        void lowerPlan_shouldThrowIllegalState() {
            Tenant t = tenant(TenantPlan.ENTERPRISE, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.upgrade(TenantPlan.BASIC, "op"))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(t.getPlan()).isEqualTo(TenantPlan.ENTERPRISE);
        }

        @Test
        void higherPlan_shouldApplyAndBumpVersion() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            t.upgrade(TenantPlan.PROFESSIONAL, "alice");
            assertThat(t.getPlan()).isEqualTo(TenantPlan.PROFESSIONAL);
            assertThat(t.getVersion()).isEqualTo(1L);
            assertThat(t.getUpdateBy()).isEqualTo("alice");
            assertThat(t.getUpdateTime()).isNotNull();
        }

        @Test
        void nullCurrentPlan_shouldThrowNpe_knownGap() {
            // 已知缺口：upgrade 直接 this.plan.ordinal()，未判当前 plan 是否为空。
            // 本用例锁住现状而非掩盖它——若要改为业务异常，需主人裁决后另批处理。
            Tenant t = tenant(null, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.upgrade(TenantPlan.BASIC, "op"))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("套餐降级")
    class Downgrade {

        @Test
        void nullTarget_shouldThrowIllegalArgument() {
            Tenant t = tenant(TenantPlan.ENTERPRISE, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.downgrade(null, "op"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void sameOrHigherPlan_shouldThrowIllegalState() {
            Tenant t = tenant(TenantPlan.STANDARD, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.downgrade(TenantPlan.STANDARD, "op"))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> t.downgrade(TenantPlan.ENTERPRISE, "op"))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(t.getVersion()).isZero();
        }

        @Test
        void lowerPlan_shouldApply() {
            Tenant t = tenant(TenantPlan.ENTERPRISE, TenantStatus.NORMAL);
            t.downgrade(TenantPlan.BASIC, "bob");
            assertThat(t.getPlan()).isEqualTo(TenantPlan.BASIC);
            assertThat(t.getVersion()).isEqualTo(1L);
            assertThat(t.getUpdateBy()).isEqualTo("bob");
        }
    }

    @Nested
    @DisplayName("续期")
    class Renew {

        @Test
        void nullDate_shouldThrow() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.renew(null, "op"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("续期日期必须晚于当前时间");
        }

        @Test
        void pastDate_shouldThrow() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            assertThatThrownBy(() -> t.renew(LocalDateTime.now().minusDays(1), "op"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(t.getVersion()).isZero();
        }

        @Test
        void futureDate_shouldSetExpireDate() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            LocalDateTime target = LocalDateTime.now().plusDays(90);
            t.renew(target, "op");
            assertThat(t.getExpireDate()).isEqualTo(target);
            assertThat(t.getStatus()).isEqualTo(TenantStatus.NORMAL);
        }

        @Test
        void expiredTenant_shouldBecomeNormal() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.EXPIRED);
            t.renew(LocalDateTime.now().plusDays(10), "op");
            assertThat(t.getStatus()).isEqualTo(TenantStatus.NORMAL);
        }

        @Test
        void suspendedTenant_shouldStaySuspended() {
            // 续期只把 EXPIRED 拉回 NORMAL，不应顺手解除 SUSPENDED
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.SUSPENDED);
            t.renew(LocalDateTime.now().plusDays(10), "op");
            assertThat(t.getStatus()).isEqualTo(TenantStatus.SUSPENDED);
        }
    }

    @Nested
    @DisplayName("状态迁移守卫")
    class Transitions {

        @Test
        void suspend_fromNormal_shouldSuspend() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            t.suspend("op");
            assertThat(t.getStatus()).isEqualTo(TenantStatus.SUSPENDED);
            assertThat(t.getVersion()).isEqualTo(1L);
        }

        @Test
        void suspend_fromExpired_shouldBeNoOp() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.EXPIRED);
            t.suspend("op");
            assertThat(t.getStatus()).isEqualTo(TenantStatus.EXPIRED);
            assertThat(t.getVersion()).isZero();
        }

        @Test
        void reactivate_fromSuspended_shouldNormalize() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.SUSPENDED);
            t.reactivate("op");
            assertThat(t.getStatus()).isEqualTo(TenantStatus.NORMAL);
        }

        @Test
        void reactivate_fromExpired_shouldBeNoOp() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.EXPIRED);
            t.reactivate("op");
            assertThat(t.getStatus()).isEqualTo(TenantStatus.EXPIRED);
            assertThat(t.getVersion()).isZero();
        }

        @Test
        void expire_shouldBeIdempotent() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            t.expire("op");
            assertThat(t.getStatus()).isEqualTo(TenantStatus.EXPIRED);
            assertThat(t.getVersion()).isEqualTo(1L);
            t.expire("op");
            assertThat(t.getVersion()).isEqualTo(1L);   // 已过期不再 bump
        }
    }

    @Nested
    @DisplayName("可用性判定")
    class Availability {

        @Test
        void nullExpireDate_shouldNotBeExpired() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            t.setExpireDate(null);
            assertThat(t.isExpired()).isFalse();
            assertThat(t.isAvailable()).isTrue();
        }

        @Test
        void pastExpireDate_shouldBeExpiredAndUnavailable() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.NORMAL);
            t.setExpireDate(LocalDateTime.now().minusDays(1));
            assertThat(t.isExpired()).isTrue();
            assertThat(t.isAvailable()).isFalse();
        }

        @Test
        void suspendedWithFutureDate_shouldBeUnavailable() {
            Tenant t = tenant(TenantPlan.BASIC, TenantStatus.SUSPENDED);
            assertThat(t.isExpired()).isFalse();
            assertThat(t.isAvailable()).isFalse();
        }
    }
}
