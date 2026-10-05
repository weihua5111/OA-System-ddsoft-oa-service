package org.flowengine.workflow.domain.model.value;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link WorkflowPageResult} 的分页边界测试。
 */
@Tag("dev")
@Tag("local")
class WorkflowPageResultTest {

    @Test
    @DisplayName("总页数按记录数向上取整")
    void shouldRoundPagesUp() {
        WorkflowPageResult<String> result = WorkflowPageResult.of(
                List.of("a", "b"), 21, 2, 10);

        assertThat(result.getRows()).containsExactly("a", "b");
        assertThat(result.getTotal()).isEqualTo(21);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);
        assertThat(result.getPages()).isEqualTo(3);
    }

    @Test
    @DisplayName("页大小非正数时总页数为零")
    void shouldUseZeroPagesForNonPositivePageSize() {
        WorkflowPageResult<String> result = WorkflowPageResult.of(
                List.of("a"), 1, 1, 0);

        assertThat(result.getPages()).isZero();
    }

    @Test
    @DisplayName("空分页结果返回不可变空列表和零条记录")
    void shouldCreateEmptyPage() {
        WorkflowPageResult<String> result = WorkflowPageResult.empty(3, 20);

        assertThat(result.getRows()).isEmpty();
        assertThat(result.getTotal()).isZero();
        assertThat(result.getPageNum()).isEqualTo(3);
        assertThat(result.getPageSize()).isEqualTo(20);
        assertThat(result.getPages()).isZero();
    }
}
