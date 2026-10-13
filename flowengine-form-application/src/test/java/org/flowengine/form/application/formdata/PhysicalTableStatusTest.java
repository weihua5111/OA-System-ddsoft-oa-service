package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261013-chenweihua: 物理表同步状态枚举测试
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>为什么 fromCode 必须对未知值降级而不是抛异常</b>：
 * 状态表是「观测设施」，它坏了不该让建表流程失败。
 * 若这里抛 IllegalArgumentException，异步建表线程会被打断，
 * 用户看到的是「保存失败」而实际表单已保存成功 —— 比不给状态更糟。</p>
 */
@Tag("dev")
class PhysicalTableStatusTest {

    @ParameterizedTest(name = "fromCode(\"{0}\") => {1}")
    @CsvSource({
            "PENDING,      PENDING",
            "SYNCING,      SYNCING",
            "SUCCESS,      SUCCESS",
            "FAILED,       FAILED",
            "NOT_REQUIRED, NOT_REQUIRED",
            "pending,      PENDING",      // 小写
            "success,      SUCCESS",      // 小写
            "Success,      SUCCESS",      // 混合大小写
            "'  SUCCESS  ', SUCCESS"       // 前后空格（DB 里 varchar 常带空格）
    })
    @DisplayName("正常值与容错值应正确反解")
    void fromCode_validInputs(String code, PhysicalTableStatus expected) {
        assertEquals(expected, PhysicalTableStatus.fromCode(code));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "UNKNOWN_STATUS", "SUCCESSFUL", "123"})
    @DisplayName("null/空/非法值必须降级为 PENDING，不能抛异常")
    void fromCode_invalidInputs_degradeToPending(String code) {
        PhysicalTableStatus result = PhysicalTableStatus.fromCode(code);
        assertEquals(PhysicalTableStatus.PENDING, result,
                "非法状态值必须降级为 PENDING —— 观测设施出错不应中断建表流程");
    }

    @Test
    @DisplayName("终态判定：SUCCESS/FAILED/NOT_REQUIRED 为终态")
    void isTerminal_onlyForFinalStates() {
        assertTrue(PhysicalTableStatus.SUCCESS.isTerminal());
        assertTrue(PhysicalTableStatus.FAILED.isTerminal());
        assertTrue(PhysicalTableStatus.NOT_REQUIRED.isTerminal());

        assertFalse(PhysicalTableStatus.PENDING.isTerminal());
        assertFalse(PhysicalTableStatus.SYNCING.isTerminal());
    }

    @Test
    @DisplayName("进行中判定：PENDING/SYNCING 为进行中")
    void isInProgress_onlyForRunningStates() {
        assertTrue(PhysicalTableStatus.PENDING.isInProgress());
        assertTrue(PhysicalTableStatus.SYNCING.isInProgress());

        assertFalse(PhysicalTableStatus.SUCCESS.isInProgress());
        assertFalse(PhysicalTableStatus.FAILED.isInProgress());
        assertFalse(PhysicalTableStatus.NOT_REQUIRED.isInProgress());
    }

    @Test
    @DisplayName("🔴 进行中与终态必须互斥且完备 —— 前端据此决定要不要继续轮询")
    void inProgressAndTerminal_areMutuallyExclusiveAndExhaustive() {
        for (PhysicalTableStatus s : PhysicalTableStatus.values()) {
            boolean progress = s.isInProgress();
            boolean terminal = s.isTerminal();
            assertFalse(progress && terminal,
                    s + " 不能同时是进行中和终态，否则前端轮询逻辑会冲突");
            // 此刻新增枚举值时若忘了实现判定，这里会红
            assertTrue(progress || terminal,
                    s + " 必须明确归类为进行中或终态，不能两者都不是");
        }
    }

    @Test
    @DisplayName("枚举值名必须与数据库 status 列约定一致")
    void enumNames_matchDatabaseConvention() {
        // 这些字面量会被写进 fe_frm_table_sync_status.status 列，
        // 且前端按字符串比较。改枚举名 = 破坏前后端契约。
        assertEquals(5, PhysicalTableStatus.values().length);
        assertEquals("PENDING", PhysicalTableStatus.PENDING.name());
        assertEquals("SYNCING", PhysicalTableStatus.SYNCING.name());
        assertEquals("SUCCESS", PhysicalTableStatus.SUCCESS.name());
        assertEquals("FAILED", PhysicalTableStatus.FAILED.name());
        assertEquals("NOT_REQUIRED", PhysicalTableStatus.NOT_REQUIRED.name());
    }
}
