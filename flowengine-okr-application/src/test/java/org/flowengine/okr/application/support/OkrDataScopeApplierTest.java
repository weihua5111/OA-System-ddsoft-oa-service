package org.flowengine.okr.application.support;

import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据权限应用点测试（方案 §4 M10「自建 sys_dept 数据权限」的落地侧）。
 *
 * <p>20261010-chenweihua：{@link OkrDataScopeFilter} 只描述「过滤条件是什么」，
 * 而本类守的是「各查询链路有没有真的用它」——两者是不同层次的错：
 *
 * <ul>
 *   <li>Filter 写错 = 条件本身错。有 {@link OkrDataScopeFilterTest} 守着。</li>
 *   <li>Filter 对了但没人调 = <b>权限整个失效，且不报错</b>。这才是本类要防的。</li>
 * </ul>
 *
 * <p>本类同时固定一个关键决策：<b>「越权读单条」必须抛异常，不能静默返回空</b>。
 * 列表页静默返回空是可接受的（避免泄露「存在但你看不到」这一信息）；
 * 但详情页若静默返回空，调用方会把 null 当成「记录被删了」而继续往下走，
 * 最终表现为难以定位的空指针或缺字段，而不是一个明确的「无权访问」。
 */
@Tag("dev")
@DisplayName("数据权限应用点")
class OkrDataScopeApplierTest {

    @Nested
    @Tag("dev")
    @DisplayName("ALL 档位")
    class All {

        @Test
        @Tag("dev")
        @DisplayName("ALL：任何部门/任何负责人都放行")
        void shouldAllowEverything() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.all());

            assertTrue(applier.allowsDept(999L));
            assertTrue(applier.allowsDept(null));
            assertTrue(applier.allowsOwner(999L));
            assertTrue(applier.allowsOwner(null));
            assertFalse(applier.deniesAll());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("DEPT 档位")
    class Dept {

        @Test
        @Tag("dev")
        @DisplayName("白名单内的部门放行，白名单外的拒绝")
        void shouldAllowOnlyListedDepts() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L, 101L), 1L));

            assertTrue(applier.allowsDept(100L));
            assertTrue(applier.allowsDept(101L));
            assertFalse(applier.allowsDept(200L), "别的部门必须被拦住");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 数据没有 deptId 时拒绝——即使用户能看某个部门")
        void shouldDenyWhenDataHasNoDept() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L), 1L));

            assertFalse(applier.allowsDept(null),
                    "无归属的数据不能因为「过滤条件为空」就放行");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 拿不到部门（deniesAll）：全部拒绝，绝不退化成全公司可见")
        void shouldDenyAllWhenNoDept() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(), 1L));

            assertTrue(applier.deniesAll());
            assertFalse(applier.allowsDept(100L));
            assertFalse(applier.allowsOwner(1L));
        }

        @Test
        @Tag("dev")
        @DisplayName("DEPT 档位不看 owner：本人不在部门内也不额外放行")
        void shouldNotWidenByOwner() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L), 1L));

            assertFalse(applier.allowsOwner(1L),
                    "负责人匹配不属于 DEPT 档位的判定依据，避免口径混乱");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("SELF 档位")
    class Self {

        @Test
        @Tag("dev")
        @DisplayName("仅本人负责的数据放行")
        void shouldAllowOwnDataOnly() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.self(7L));

            assertTrue(applier.allowsOwner(7L));
            assertFalse(applier.allowsOwner(8L));
        }

        @Test
        @Tag("dev")
        @DisplayName("SELF 档位不看部门")
        void shouldNotWidenByDept() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.self(7L));

            assertFalse(applier.allowsDept(100L));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 拿不到用户：全部拒绝")
        void shouldDenyAllWhenNoUser() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.self(null));

            assertTrue(applier.deniesAll());
            assertFalse(applier.allowsOwner(7L));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("越权读取（详情/单条）")
    class DetailGuard {

        @Test
        @Tag("dev")
        @DisplayName("有权限时不抛异常")
        void shouldPassWhenAllowed() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L), 1L));

            applier.assertDeptReadable(100L);
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 越权读取必须抛异常，不能静默返回空——否则调用方会把「无权」当成「不存在」")
        void shouldThrowOnCrossDeptRead() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L), 1L));

            assertThrows(org.flowengine.common.core.exception.ServiceException.class,
                    () -> applier.assertDeptReadable(200L));
        }

        @Test
        @Tag("dev")
        @DisplayName("deniesAll 时读取任何数据都抛异常")
        void shouldThrowWhenDeniesAll() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(), 1L));

            assertThrows(org.flowengine.common.core.exception.ServiceException.class,
                    () -> applier.assertDeptReadable(100L));
        }

        @Test
        @Tag("dev")
        @DisplayName("SELF 档位下读取他人目标抛异常")
        void shouldThrowOnOthersData() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.self(7L));

            applier.assertOwnerReadable(7L);
            assertThrows(org.flowengine.common.core.exception.ServiceException.class,
                    () -> applier.assertOwnerReadable(8L));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("取数收窄（列表）")
    class Narrowing {

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位不做收窄：调用方指定什么就原样下推")
        void shouldNotNarrowWhenUnlimited() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.all());

            // 注意：ALL 的语义是「不额外收窄」，不是「忽略调用方的入参」。
            // 调用方筛选部门 100 时，即便有权看全部，也应当只看 100。
            assertEquals(List.of(100L), applier.narrowDeptIds(List.of(100L),
                    () -> List.of(100L, 101L, 102L)));
        }

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位 + 调用方未指定部门：返回 null 表示不限（而非列全部部门）")
        void shouldReturnNullWhenUnlimitedAndUnspecified() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.all());

            assertTrue(applier.narrowDeptIds(null, () -> List.of(100L, 101L)) == null,
                    "ALL + 未指定 = 不加部门条件，由 SQL 层跳过该过滤（此时 null 是正确表达）");
        }

        @Test
        @Tag("dev")
        @DisplayName("DEPT 档位取交集：调用方指定的部门超出了可见范围时收窄")
        void shouldIntersectWithVisibleDepts() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L, 101L), 1L));

            assertEquals(List.of(100L), applier.narrowDeptIds(List.of(100L),
                    () -> List.of(100L, 101L, 102L)));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 调用方不指定部门时，用可见部门全量收窄（而不是不过滤）")
        void shouldApplyVisibleDeptsWhenCallerOmits() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L, 101L), 1L));

            assertEquals(List.of(100L, 101L), applier.narrowDeptIds(null,
                    () -> List.of(100L, 101L, 102L)),
                    "不传部门 = 看「我能看的全部」，不是「看全部」");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 交集为空时返回空列表，不是 null 也不是「不过滤」")
        void shouldReturnEmptyWhenNoIntersection() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L), 1L));

            List<Long> result = applier.narrowDeptIds(List.of(999L),
                    () -> List.of(100L, 101L));
            assertNotNull_(result);
            assertTrue(result.isEmpty(), "空交集必须显式返回空集合，让调用方走「查不到」分支");
        }

        @Test
        @Tag("dev")
        @DisplayName("deniesAll 时收窄结果为「不可能匹配」的空集合")
        void shouldNarrowToEmptyWhenDeniesAll() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(), 1L));

            assertTrue(applier.narrowDeptIds(null, () -> List.of(100L)).isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("SELF 档位下部门收窄退化为空（部门维度对 SELF 无意义）")
        void selfScopeNarrowsDeptToEmpty() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(OkrDataScopeFilter.self(7L));

            assertTrue(applier.narrowDeptIds(null, () -> List.of(100L, 101L)).isEmpty(),
                    "SELF 不看部门，只能靠 owner 收窄；部门维度的收窄结果必须是空集");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("枚举对位")
    class ScopeMapping {

        @Test
        @Tag("dev")
        @DisplayName("DEPT 档位对外暴露的码值与枚举一致（前端按码值切文案）")
        void exposesScopeCode() {
            OkrDataScopeApplier applier = new OkrDataScopeApplier(
                    OkrDataScopeFilter.dept(List.of(100L), 1L));

            assertEquals(OkrDataScopeEnum.DEPT, applier.scope());
        }
    }

    private static void assertNotNull_(Object o) {
        org.junit.jupiter.api.Assertions.assertNotNull(o);
    }
}
