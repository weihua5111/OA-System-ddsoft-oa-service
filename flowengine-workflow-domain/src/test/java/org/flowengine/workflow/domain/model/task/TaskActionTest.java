package org.flowengine.workflow.domain.model.task;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Tag;

/**
 * {@link TaskAction} 操作类型判定测试。
 */
@Tag("dev")
@Tag("local")
class TaskActionTest {

    @ParameterizedTest(name = "操作类型 {0} 的判定结果应符合约定")
    @CsvSource({
            "complete, true, false, false, false",
            "claim, false, true, false, false",
            "delegate, false, false, true, false",
            "transfer, false, false, false, true",
            "reject, false, false, false, false"
    })
    @DisplayName("准确识别需要分派处理的操作类型")
    void shouldRecognizeActionType(String actionType, boolean complete, boolean claim,
                                   boolean delegate, boolean transfer) {
        TaskAction action = TaskAction.builder().actionType(actionType).build();

        assertThat(action.isComplete()).isEqualTo(complete);
        assertThat(action.isClaim()).isEqualTo(claim);
        assertThat(action.isDelegate()).isEqualTo(delegate);
        assertThat(action.isTransfer()).isEqualTo(transfer);
    }
}
