package org.flowengine.common.core.utils;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 批量操作验证工具类
 * <p>
 * 用于验证批量操作的参数，防止数据量过大导致性能问题。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class BatchValidationUtils {

    /**
     * 默认最大批量大小
     */
    private static final int DEFAULT_MAX_BATCH_SIZE = 1000;

    /**
     * 验证批量操作大小
     *
     * @param size 实际批量大小
     * @param operation 操作描述（用于错误信息）
     * @throws ServiceException 如果批量大小超过限制
     */
    public static void validateBatchSize(int size, String operation) {
        validateBatchSize(size, DEFAULT_MAX_BATCH_SIZE, operation);
    }

    /**
     * 验证批量操作大小（自定义最大限制）
     *
     * @param size 实际批量大小
     * @param maxSize 最大允许批量大小
     * @param operation 操作描述（用于错误信息）
     * @throws ServiceException 如果批量大小超过限制
     */
    public static void validateBatchSize(int size, int maxSize, String operation) {
        if (size <= 0) {
            throw new ServiceException(operation + "：批量大小必须大于0");
        }
        if (size > maxSize) {
            throw new ServiceException(operation + "：批量大小不能超过" + maxSize + "，当前为" + size);
        }
    }
}