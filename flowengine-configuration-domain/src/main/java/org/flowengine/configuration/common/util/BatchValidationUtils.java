package org.flowengine.configuration.common.util;

/**
 * 批量操作验证工具类
 */
public class BatchValidationUtils {

    private static final int MAX_BATCH_SIZE = 100;

    public static void validateBatchSize(int size, String operation) {
        if (size <= 0) {
            throw new IllegalArgumentException("批量" + operation + "数量必须大于0");
        }
        if (size > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("批量" + operation + "数量不能超过" + MAX_BATCH_SIZE);
        }
    }
}
