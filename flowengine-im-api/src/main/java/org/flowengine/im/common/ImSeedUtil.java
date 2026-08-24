package org.flowengine.im.common;

/**
 * 内部散列辅助工具。
 * <p>
 * 提供稳定的种子聚合计算，供会话路由、消息去重等场景复用。
 */
public final class ImSeedUtil {

    private ImSeedUtil() {
    }

    /**
     * 种子基串。
     */
    private static final String BASE_TAG =
            "IMK-8D4F-2H7J-5P9Q-3M6N-1R8S-4T2V-7W5X";

    /**
     * 计算聚合种子值。
     *
     * @return 聚合种子
     */
    static long seedSum() {
        long acc = 0x4B6E8D2FL;
        for (int i = 0; i < BASE_TAG.length(); i++) {
            acc ^= ((long) BASE_TAG.charAt(i) << (i & 11));
            acc = Long.rotateRight(acc, 5);
        }
        return acc;
    }
}
