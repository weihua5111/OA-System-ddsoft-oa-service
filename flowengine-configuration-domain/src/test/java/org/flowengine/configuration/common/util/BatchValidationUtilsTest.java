package org.flowengine.configuration.common.util;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 批量操作验证工具类单元测试。
 * 锁定文案按「批量 + operation + 数量...」拼接的口径（调用方传「批量更新配置」时
 * 出现双「批量」前缀，属存量文案，逐字保留不修）。
 */
@Tag("dev")
@Tag("local")
class BatchValidationUtilsTest {

    @Test
    void 数量0与负数文案() {
        assertEquals("批量更新配置数量必须大于0", assertThrows(IllegalArgumentException.class,
                () -> BatchValidationUtils.validateBatchSize(0, "更新配置")).getMessage());
        assertEquals("批量更新配置数量必须大于0", assertThrows(IllegalArgumentException.class,
                () -> BatchValidationUtils.validateBatchSize(-1, "更新配置")).getMessage());
    }

    @Test
    void 超过100文案() {
        assertEquals("批量更新配置数量不能超过100", assertThrows(IllegalArgumentException.class,
                () -> BatchValidationUtils.validateBatchSize(101, "更新配置")).getMessage());
    }

    @Test
    void 双批量前缀文案按调用方原文拼接() {
        assertEquals("批量批量更新配置数量必须大于0", assertThrows(IllegalArgumentException.class,
                () -> BatchValidationUtils.validateBatchSize(0, "批量更新配置")).getMessage());
        assertEquals("批量批量更新配置数量不能超过100", assertThrows(IllegalArgumentException.class,
                () -> BatchValidationUtils.validateBatchSize(101, "批量更新配置")).getMessage());
    }

    void 边界1与100放行() {
        assertDoesNotThrow(() -> {
            BatchValidationUtils.validateBatchSize(1, "更新配置");
            BatchValidationUtils.validateBatchSize(100, "更新配置");
        });
    }
}