package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.TestConclusion;
import org.flowengine.audit.domain.model.enums.TestResult;
import org.flowengine.audit.domain.model.enums.TestType;
import org.flowengine.common.core.exception.ServiceException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 控制测试抽样规则（R-TEST-001）：样本量下限校验、样本可复现抽取（同一种子同一结果）。
 * <p>
 * 样本量下限：总体不超过普查阈值时全查；否则关键控制最低 25 个、非关键控制最低 10 个，且样本量不得超过总体。
 */
public final class TestSampleRule {

    /** 总体条数 ≤ 该阈值时实施全查（普查） */
    public static final int CENSUS_THRESHOLD = 25;

    /** 关键控制样本量下限 */
    public static final int MIN_SAMPLE_KEY = 25;

    /** 非关键控制样本量下限 */
    public static final int MIN_SAMPLE_NORMAL = 10;

    private TestSampleRule() {
    }

    /** 按总体与是否关键控制计算样本量下限。 */
    public static int minimumSampleSize(int populationSize, int isKeyControl) {
        if (populationSize <= 0) {
            return 0;
        }
        if (populationSize <= CENSUS_THRESHOLD) {
            return populationSize;
        }
        return isKeyControl == 1 ? MIN_SAMPLE_KEY : MIN_SAMPLE_NORMAL;
    }

    /** 校验样本量满足下限且不超过总体；不满足抛 AUD-TEST-422。 */
    public static void assertSampleSizeEnough(int populationSize, int sampleSize, int isKeyControl) {
        if (populationSize <= 0) {
            throw new ServiceException("AUD-TEST-422 总体条数必须大于 0", 422);
        }
        if (sampleSize <= 0) {
            throw new ServiceException("AUD-TEST-422 样本量必须大于 0", 422);
        }
        if (sampleSize > populationSize) {
            throw new ServiceException("AUD-TEST-422 样本量不能超过总体条数", 422);
        }
        int minimum = minimumSampleSize(populationSize, isKeyControl);
        if (sampleSize < minimum) {
            throw new ServiceException("AUD-TEST-422 样本量 " + sampleSize + " 低于下限 " + minimum + "（总体 "
                    + populationSize + "，" + (isKeyControl == 1 ? "关键控制" : "非关键控制") + "）", 422);
        }
    }

    /**
     * 确定性抽样：同一种子（seed）与同一总体、样本量得到完全相同的样本下标，便于复核复现。
     *
     * @param populationSize 总体条数
     * @param sampleSize     样本量
     * @param seed           随机种子（字符串，稳定映射为 long）
     * @return 升序排列的样本下标（0 基）
     */
    public static List<Integer> selectIndices(int populationSize, int sampleSize, String seed) {
        assertSampleSizeEnough(populationSize, sampleSize, 0);
        Random random = new Random(seedLong(seed));
        List<Integer> indices = new ArrayList<>(populationSize);
        for (int i = 0; i < populationSize; i++) {
            indices.add(i);
        }
        Collections.shuffle(indices, random);
        List<Integer> picked = new ArrayList<>(indices.subList(0, sampleSize));
        Collections.sort(picked);
        return picked;
    }

    public static void assertTestType(String testType) {
        if (testType == null || !TestType.isValid(testType)) {
            throw new ServiceException("AUD-TEST-400 测试类型仅支持 WALKTHROUGH/DESIGN/OPERATING/ITGC", 400);
        }
    }

    public static void assertConclusion(String conclusion) {
        if (conclusion == null || !TestConclusion.isValid(conclusion)) {
            throw new ServiceException("AUD-TEST-400 测试结论仅支持 EFFECTIVE/PARTIAL/INEFFECTIVE/NA", 400);
        }
    }

    public static void assertResult(String result) {
        if (result == null || !TestResult.isValid(result)) {
            throw new ServiceException("AUD-TEST-400 样本/步骤结果仅支持 PASS/DEVIATION/NA", 400);
        }
    }

    /** 种子字符串稳定映射为 long（FNV-1a 32 位扩容到 64 位），保证同一字符串跨次运行结果一致。 */
    private static long seedLong(String seed) {
        if (seed == null || seed.isBlank()) {
            return 0L;
        }
        long hash = 1469598103934665603L;
        for (int i = 0; i < seed.length(); i++) {
            hash ^= seed.charAt(i);
            hash *= 1099511628211L;
        }
        return hash;
    }
}
