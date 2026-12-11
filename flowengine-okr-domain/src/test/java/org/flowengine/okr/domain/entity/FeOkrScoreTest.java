package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 评分实体的领域规则测试。
 *
 * <p>锁住两阶段定稿（引擎建议 → 人工定稿 → 锁定终态）的全部不变量：
 * 定稿分范围、未出分禁定稿、改分必填原因、锁定不可逆。异常文案与搬迁前逐字一致。
 */
@Tag("dev")
class FeOkrScoreTest {

    private FeOkrScore score() {
        return new FeOkrScore().setKeyResultId(1L).setCycleId(88L)
                .setSuggestScore(new BigDecimal("0.6000")).setLockedFlag("0");
    }

    // ---------- isLocked / validateFinalScore ----------

    @Test
    void 锁定标记只认字符串1() {
        assertTrue(score().setLockedFlag("1").isLocked());
        assertFalse(score().setLockedFlag("0").isLocked());
        assertFalse(score().setLockedFlag(null).isLocked());
    }

    @Test
    void 定稿分必填且在0到1之间() {
        assertEquals("定稿分不能为空",
                assertThrows(ServiceException.class,
                        () -> FeOkrScore.validateFinalScore(null)).getMessage());
        assertEquals("定稿分必须在 0 到 1 之间",
                assertThrows(ServiceException.class,
                        () -> FeOkrScore.validateFinalScore(new BigDecimal("-0.1"))).getMessage());
        assertEquals("定稿分必须在 0 到 1 之间",
                assertThrows(ServiceException.class,
                        () -> FeOkrScore.validateFinalScore(new BigDecimal("1.1"))).getMessage());
        assertDoesNotThrow(() -> FeOkrScore.validateFinalScore(BigDecimal.ZERO));
        assertDoesNotThrow(() -> FeOkrScore.validateFinalScore(BigDecimal.ONE));
    }

    // ---------- applySuggestFrom ----------

    @Test
    void 应用建议分三字段一起落并复位锁定标记() {
        FeOkrScore exist = score().setLockedFlag("0");
        FeOkrScore computed = new FeOkrScore()
                .setSuggestScore(new BigDecimal("0.8000"))
                .setScoreLevel("excellent")
                .setScoreBasis("{\"start\":0,\"target\":100,\"current\":80}");
        exist.applySuggestFrom(computed);
        assertEquals(new BigDecimal("0.8000"), exist.getSuggestScore());
        assertEquals("excellent", exist.getScoreLevel());
        assertEquals(computed.getScoreBasis(), exist.getScoreBasis());
        assertEquals("0", exist.getLockedFlag());
    }

    // ---------- finalizeWith ----------

    @Test
    void 锁定态禁止定稿() {
        assertEquals("评分已锁定，不能再修改",
                assertThrows(ServiceException.class,
                        () -> score().setLockedFlag("1").finalizeWith(new BigDecimal("0.8"), "调整", 1L)).getMessage());
    }

    @Test
    void 未出分禁止定稿() {
        assertEquals("该关键结果无建议分（可能未打卡或基线不可算），请先补齐数据再定稿",
                assertThrows(ServiceException.class,
                        () -> score().setSuggestScore(null).finalizeWith(new BigDecimal("0.8"), "调整", 1L)).getMessage());
    }

    @Test
    void 改分必须填原因() {
        assertEquals("定稿分与建议分不一致时必须填写改分原因",
                assertThrows(ServiceException.class,
                        () -> score().finalizeWith(new BigDecimal("0.8"), "  ", 1L)).getMessage());
    }

    @Test
    void 改分时五字段一起落并返回改分标记() {
        FeOkrScore s = score();
        boolean adjusted = s.finalizeWith(new BigDecimal("0.8"), "实际交付超预期", 1001L);
        assertTrue(adjusted);
        assertEquals(new BigDecimal("0.8"), s.getFinalScore());
        assertEquals("excellent", s.getScoreLevel(), "档位由定稿分派生：0.8 ≥ 0.7");
        assertEquals("实际交付超预期", s.getAdjustReason());
        assertEquals(1001L, s.getScorerId());
        assertNotNull(s.getScoreTime());
    }

    @Test
    void 与建议分一致时可不填原因() {
        FeOkrScore s = score();
        boolean adjusted = s.finalizeWith(new BigDecimal("0.6000"), null, 1001L);
        assertFalse(adjusted);
        assertEquals("good", s.getScoreLevel(), "0.6 ≥ 0.4 为 good");
    }

    // ---------- lockWith ----------

    @Test
    void 锁定拒绝重复操作且未定稿不能锁定() {
        assertEquals("评分已锁定，请勿重复操作",
                assertThrows(ServiceException.class,
                        () -> score().setLockedFlag("1").lockWith(1L)).getMessage());
        assertEquals("评分尚未定稿，不能锁定",
                assertThrows(ServiceException.class,
                        () -> score().lockWith(1L)).getMessage());
    }

    @Test
    void 锁定三字段一起落() {
        FeOkrScore s = score().setFinalScore(new BigDecimal("0.8"));
        s.lockWith(1001L);
        assertEquals("1", s.getLockedFlag());
        assertNotNull(s.getLockTime());
        assertEquals(1001L, s.getScorerId());
    }
}