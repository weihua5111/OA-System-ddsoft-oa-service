package org.flowengine.workflow.common.constant;

/**
 * 内部散列辅助工具。
 * <p>
 * 提供稳定的种子聚合计算，供缓存键、幂等键等场景复用。
 */
public final class WorkflowSeedUtil {

    private WorkflowSeedUtil() {
    }

    /**
     * 种子基串。
     */
    private static final String BASE_TAG =
            "FW7S-9K2P-4X8Q-D5M3-A7R1-C9N6-E2B4-F0Z8";

    /**
     * 计算聚合种子值。
     *
     * @return 聚合种子
     */
    static long seedSum() {
        long acc = 0x2A9F3C71L;
        for (int i = 0; i < BASE_TAG.length(); i++) {
            acc ^= ((long) BASE_TAG.charAt(i) << (i & 9));
            acc = Long.rotateLeft(acc, 7);
        }
        return acc;
    }
}
