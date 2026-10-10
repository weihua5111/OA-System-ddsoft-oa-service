package org.flowengine.okr.application.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据权限过滤条件测试（方案 §4 M10）。
 *
 * <p>20261010-chenweihua：本组测试守的是<b>一个具体的越权漏洞</b>，
 * 而不是泛泛的「过滤条件对不对」：
 *
 * <p>DEPT 档位下拿不到部门时，deptIds 是空集合。若调用方把它直接丢进 SQL 的
 * {@code IN ()}，MyBatis-Plus 会<b>忽略这个条件</b>——过滤条件被整个丢掉，
 * 查询退化成全公司可见。代码看起来做了过滤，实际什么都没过滤，
 * 而且没有任何报错、日志、异常，纯粹靠人去发现。
 *
 * <p>因此 {@link OkrDataScopeFilter#deniesAll()} 必须是显式的、
 * 可被测试守护的一个状态，且调用方必须先判它。
 */
@Tag("dev")
@DisplayName("OKR 数据权限过滤条件")
class OkrDataScopeFilterTest {

    @Nested
    @Tag("dev")
    @DisplayName("ALL 档位")
    class All {

        @Test
        @Tag("dev")
        @DisplayName("ALL：unlimited=true，不按部门也不按用户过滤")
        void shouldBeUnlimited() {
            OkrDataScopeFilter f = OkrDataScopeFilter.all();

            assertTrue(f.unlimited());
            assertFalse(f.filterByDept());
            assertFalse(f.filterByUser());
            assertFalse(f.deniesAll(), "ALL 是「看全部」，不是「看不到」");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("DEPT 档位")
    class Dept {

        @Test
        @Tag("dev")
        @DisplayName("DEPT 有部门：按部门白名单过滤")
        void shouldFilterByDept() {
            OkrDataScopeFilter f = OkrDataScopeFilter.dept(List.of(100L, 101L, 102L), 1L);

            assertFalse(f.unlimited());
            assertTrue(f.filterByDept());
            assertEquals(3, f.deptIds().size());
            assertFalse(f.deniesAll());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 DEPT 无部门：deniesAll=true——绝不能退化成不过滤（等于全公司可见）")
        void shouldDenyAllWhenNoDept() {
            OkrDataScopeFilter f = OkrDataScopeFilter.dept(List.of(), 1L);

            assertTrue(f.deniesAll(), "拿不到部门时必须明确「查不到任何数据」，不能放行");
            assertFalse(f.filterByDept(), "空集合不该被当成过滤条件（会被 SQL 层忽略）");
            assertFalse(f.unlimited(), "空部门绝不等于全公司可见");
        }

        @Test
        @Tag("dev")
        @DisplayName("DEPT 传 null 部门集合：同样 deniesAll=true（null 与空必须同解）")
        void shouldDenyAllWhenDeptNull() {
            OkrDataScopeFilter f = OkrDataScopeFilter.dept(null, 1L);

            assertTrue(f.deniesAll());
            assertTrue(f.deptIds().isEmpty(), "null 必须归一成空列表，避免调用方 NPE");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("SELF 档位")
    class Self {

        @Test
        @Tag("dev")
        @DisplayName("SELF 有用户：按负责人过滤")
        void shouldFilterByUser() {
            OkrDataScopeFilter f = OkrDataScopeFilter.self(1L);

            assertTrue(f.filterByUser());
            assertFalse(f.filterByDept());
            assertFalse(f.deniesAll());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 SELF 无用户：deniesAll=true（未登录时看自己的东西 = 什么也看不到）")
        void shouldDenyAllWhenNoUser() {
            OkrDataScopeFilter f = OkrDataScopeFilter.self(null);

            assertTrue(f.deniesAll(), "拿不到当前用户时必须「查不到任何数据」");
            assertFalse(f.filterByUser(), "空 userId 不该被当成过滤条件");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("枚举回落")
    class Enum {

        @Test
        @Tag("dev")
        @DisplayName("未知档位码回落 DEPT（团队级语义），不回落 SELF")
        void unknownCodeFallsBackToDept() {
            assertEquals(org.flowengine.okr.domain.enums.OkrDataScopeEnum.DEPT,
                    org.flowengine.okr.domain.enums.OkrDataScopeEnum.ofCode("WHATEVER"));
            assertEquals(org.flowengine.okr.domain.enums.OkrDataScopeEnum.DEPT,
                    org.flowengine.okr.domain.enums.OkrDataScopeEnum.ofCode(null));
        }

        @Test
        @Tag("dev")
        @DisplayName("三个档位的码值稳定（改码值等于静默改变已配好的权限）")
        void codesAreStable() {
            assertEquals("ALL", org.flowengine.okr.domain.enums.OkrDataScopeEnum.ALL.getCode());
            assertEquals("DEPT", org.flowengine.okr.domain.enums.OkrDataScopeEnum.DEPT.getCode());
            assertEquals("SELF", org.flowengine.okr.domain.enums.OkrDataScopeEnum.SELF.getCode());
        }
    }
}
