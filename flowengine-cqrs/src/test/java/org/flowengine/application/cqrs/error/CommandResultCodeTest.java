package org.flowengine.application.cqrs.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CommandResultCode 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("CommandResultCode 测试")
@Tag("dev")
@Tag("local")
class CommandResultCodeTest {

    @Test
    @DisplayName("枚举包含所有标准错误码")
    void containsAllStandardCodes() {
        assertThat(CommandResultCode.values())
                .extracting(CommandResultCode::getCode)
                .contains(
                        "CQ-S-0000",  // 成功
                        "CQ-C-4001",  // CMD_NULL
                        "CQ-C-4003",  // CMD_NOT_REGISTERED
                        "CQ-B-5001",  // CMD_BUSINESS_ERROR
                        "CQ-S-9001",  // CMD_SYSTEM_ERROR
                        "CQ-S-9005",  // CMD_DUPLICATE_KEY
                        "CQ-S-9006",  // CMD_TIMEOUT
                        "CQ-S-9007",  // CMD_CIRCUIT_BROKEN
                        "CQ-S-9008"); // CMD_RATE_LIMITED
    }

    @Test
    @DisplayName("Category 分类正确")
    void categories_classifiedCorrectly() {
        assertThat(CommandResultCode.CMD_NULL.getCategory()).isEqualTo(CommandResultCode.Category.CLIENT);
        assertThat(CommandResultCode.CMD_BUSINESS_ERROR.getCategory()).isEqualTo(CommandResultCode.Category.BUSINESS);
        assertThat(CommandResultCode.CMD_SYSTEM_ERROR.getCategory()).isEqualTo(CommandResultCode.Category.SYSTEM);
        assertThat(CommandResultCode.SUCCESS.getCategory()).isEqualTo(CommandResultCode.Category.SUCCESS);
    }

    @Test
    @DisplayName("可重试错误码标识正确")
    void retryableClassifiedCorrectly() {
        assertThat(CommandResultCode.CMD_SYSTEM_ERROR.isRetryable()).isTrue();
        assertThat(CommandResultCode.CMD_DATABASE_ERROR.isRetryable()).isTrue();
        assertThat(CommandResultCode.CMD_TIMEOUT.isRetryable()).isTrue();
        assertThat(CommandResultCode.CMD_BUSINESS_ERROR.isRetryable()).isFalse();
        assertThat(CommandResultCode.CMD_NULL.isRetryable()).isFalse();
    }

    @Test
    @DisplayName("fromCode 解析标准错误码")
    void fromCode_parsesStandardCodes() {
        assertThat(CommandResultCode.fromCode("CQ-S-9001")).isEqualTo(CommandResultCode.CMD_SYSTEM_ERROR);
        assertThat(CommandResultCode.fromCode("CMD_BUSINESS_ERROR")).isEqualTo(CommandResultCode.CMD_BUSINESS_ERROR);
        assertThat(CommandResultCode.fromCode(null)).isNull();
        assertThat(CommandResultCode.fromCode("UNKNOWN")).isNull();
    }

    @Test
    @DisplayName("severity 字段非空")
    void severity_isNotNull() {
        for (CommandResultCode code : CommandResultCode.values()) {
            assertThat(code.getSeverity()).as("code=%s severity", code).isNotNull();
        }
    }
}
