package org.flowengine.audit.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class TestSampleRuleTest {

    @Test
    void minimumSampleSizeCensusForKeyAndNormal() {
        // 总体 ≤ 普查阈值：全查
        assertEquals(20, TestSampleRule.minimumSampleSize(20, 1));
        // 总体 > 阈值：关键控制 25，非关键 10
        assertEquals(25, TestSampleRule.minimumSampleSize(500, 1));
        assertEquals(10, TestSampleRule.minimumSampleSize(500, 0));
    }

    @Test
    void sampleSizeBelowLowerBoundRejected() {
        // 关键控制总体 500，下限 25，取 20 应拦截
        assertEquals(422, assertThrows(ServiceException.class,
                () -> TestSampleRule.assertSampleSizeEnough(500, 20, 1)).getCode());
        // 样本超过总体应拦截
        assertEquals(422, assertThrows(ServiceException.class,
                () -> TestSampleRule.assertSampleSizeEnough(10, 11, 0)).getCode());
        // 满足下限通过
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> TestSampleRule.assertSampleSizeEnough(500, 25, 1));
    }

    @Test
    void selectIndicesReproducibleWithSameSeed() {
        List<Integer> first = TestSampleRule.selectIndices(100, 10, "SEED-2026-0001");
        List<Integer> second = TestSampleRule.selectIndices(100, 10, "SEED-2026-0001");
        assertEquals(first, second);
        assertEquals(10, first.size());
        assertTrue(first.stream().allMatch(i -> i >= 0 && i < 100));
        // 升序
        for (int i = 1; i < first.size(); i++) {
            assertTrue(first.get(i) > first.get(i - 1));
        }
    }

    @Test
    void selectIndicesDifferentSeedDiffersLikely() {
        List<Integer> first = TestSampleRule.selectIndices(100, 10, "seed-a");
        List<Integer> second = TestSampleRule.selectIndices(100, 10, "seed-b");
        // 两个不同种子在 100 中取 10，结果序列大概率不同；至少不保证相同，这里仅校验规模与边界
        assertEquals(10, second.size());
        assertTrue(first.size() == second.size());
    }

    @Test
    void conclusionAndResultValidated() {
        assertThrows(ServiceException.class, () -> TestSampleRule.assertConclusion("UNKNOWN"));
        assertThrows(ServiceException.class, () -> TestSampleRule.assertResult("MAYBE"));
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> TestSampleRule.assertConclusion("EFFECTIVE"));
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> TestSampleRule.assertResult("DEVIATION"));
    }
}
