package org.flowengine.crm.infrastructure.repository.support;

import org.apache.ibatis.executor.BatchResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmBatchSupport} 批量影响行数口径锁定。
 *
 * <p>钉死：SUCCESS_NO_INFO(-2) 按 1 计（成功但行数未知），
 * null results / null updateCounts 计 0，正常行数照加。
 */
@DisplayName("CrmBatchSupport 批量影响行数口径")
@Tag("dev")
@Tag("local")
class CrmBatchSupportTest {

    private static BatchResult counts(int... values) {
        BatchResult result = new BatchResult(null, null);
        result.setUpdateCounts(values);
        return result;
    }

    @Test
    @DisplayName("results 为 null 或空列表计 0")
    void 空结果计零() {
        assertThat(CrmBatchSupport.sumAffected(null)).isZero();
        assertThat(CrmBatchSupport.sumAffected(List.of())).isZero();
    }

    @Test
    @DisplayName("updateCounts 为 null 的批次计 0，不抛 NPE，其余批次照加")
    void null批次计零() {
        assertThat(CrmBatchSupport.sumAffected(Arrays.asList(counts(1, 2), new BatchResult(null, null))))
                .isEqualTo(3);
        assertThat(CrmBatchSupport.sumAffected(List.of(new BatchResult(null, null)))).isZero();
    }

    @Test
    @DisplayName("SUCCESS_NO_INFO(-2) 按 1 计：成功但行数未知，不能算成负数")
    void 负数按1计() {
        assertThat(CrmBatchSupport.sumAffected(List.of(counts(-2, 2, -2)))).isEqualTo(4);
        assertThat(CrmBatchSupport.sumAffected(List.of(counts(-2, -2)))).isEqualTo(2);
    }

    @Test
    @DisplayName("正常行数照加，多批次累加；0 行照计 0")
    void 正常行数累加() {
        assertThat(CrmBatchSupport.sumAffected(List.of(counts(1, 0, 3), counts(2)))).isEqualTo(6);
        assertThat(CrmBatchSupport.sumAffected(List.of(counts(0, 0)))).isZero();
    }
}