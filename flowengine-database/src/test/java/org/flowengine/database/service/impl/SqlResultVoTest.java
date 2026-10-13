package org.flowengine.database.service.impl;

import org.flowengine.database.domain.vo.SqlResultVo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SQL 执行结果 VO 的契约测试。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>存在的理由（一次真实压测的复盘）：</b></p>
 * <p>原 {@code SqlResultVo} 没有 {@code total} / {@code truncated} / {@code truncatedRows}，
 * 前端拿不到任何「结果被截断了」的信号，只能默默显示部分数据。
 * 在运维场景下这是危险的误解 —— 用户会以为看到的就是全部。
 * 本测试把「必须如实告知截断」这条契约固化。</p>
 */
@Tag("dev")
class SqlResultVoTest {

    @Nested
    @DisplayName("successQueryPaged —— 分页结果契约")
    class PagedResultTest {

        @Test
        @DisplayName("未截断时 total 为精确总数、truncated=false")
        void notTruncated_givesExactTotal() {
            List<Map<String, Object>> rows = new ArrayList<>();
            rows.add(Map.of("id", 1));
            rows.add(Map.of("id", 2));

            SqlResultVo vo = SqlResultVo.successQueryPaged(
                    rows, List.of(), 15L, 2L, false, 0);

            assertTrue(vo.getSuccess());
            assertEquals(2L, vo.getTotal(), "未截断时 total 必须是精确总数");
            assertFalse(vo.getTruncated(), "未截断时 truncated 必须为 false");
            assertEquals(0, vo.getTruncatedRows());
            assertEquals("查询成功", vo.getMessage());
        }

        @Test
        @DisplayName("truncated=true 且 total=-1 时，message 必须提示已截断")
        void truncated_mustWarnUser() {
            List<Map<String, Object>> rows = new ArrayList<>();
            rows.add(Map.of("id", 1));

            SqlResultVo vo = SqlResultVo.successQueryPaged(
                    rows, List.of(), 100L, -1L, true, -1);

            assertTrue(vo.getTruncated());
            assertEquals(-1L, vo.getTotal(),
                    "🔴 触及硬上限时 total 必须是 -1（未知），给数字等于撒谎");
            assertTrue(vo.getMessage().contains("截断"),
                    "🔴 截断时 message 必须明确告知用户，实际: " + vo.getMessage());
        }

        @Test
        @DisplayName("elapsedMs 必须与 executeTime 一致（前端两处都在用）")
        void elapsedMs_mirrorsExecuteTime() {
            SqlResultVo vo = SqlResultVo.successQueryPaged(
                    List.of(Map.of("id", 1)), List.of(), 42L, 1L, false, 0);

            assertEquals(42L, vo.getElapsedMs());
            assertEquals(vo.getExecuteTime(), vo.getElapsedMs(),
                    "elapsedMs 是 executeTime 的联调契约别名，值必须相同");
        }
    }

    @Nested
    @DisplayName("successQuery —— 旧签名兼容")
    class LegacyFactoryTest {

        @Test
        @DisplayName("存量调用方拿到的结果必须自带 truncated=false，不能是 null")
        void legacyFactory_setsTruncatedFalse() {
            List<Map<String, Object>> rows = new ArrayList<>();
            rows.add(Map.of("id", 1));

            SqlResultVo vo = SqlResultVo.successQuery(rows, List.of(), 5L);

            assertNotNull(vo.getTruncated(),
                    "🔴 truncated 默认值若为 null，前端 if(result.truncated) 判断会漏");
            assertFalse(vo.getTruncated());
            assertEquals(1L, vo.getTotal());
        }
    }

    @Nested
    @DisplayName("failure —— 失败路径")
    class FailureTest {

        @Test
        @DisplayName("失败时必须 success=false 且 errorMessage 非空")
        void failure_hasErrorMessage() {
            SqlResultVo vo = SqlResultVo.failure("查询超时", 10L);

            assertFalse(vo.getSuccess());
            assertEquals(500, vo.getCode());
            assertEquals("查询超时", vo.getErrorMessage());
            // 🔴 失败路径不得声称「结果完整」—— 否则前端会照常渲染空表格并显示"无数据"，
            //    用户以为查成功了，只是没查到。这是运维场景里最容易误判的一种失败。
            assertTrue(vo.getTruncated() == null || !vo.getTruncated(),
                    "失败时不得声称结果完整（truncated 应为 false 或 null）");
        }
    }
}
