package org.flowengine.workflow.domain.model.value;

import lombok.Data;
import lombok.Builder;

/**
 * 流程实例统计值对象
 * 定义统计结果的领域模型，与外部 DTO 解耦。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
public class ProcessInstanceStatisticsVO {

    private String userId;
    private String groupId;
    private long timestamp;

    @Builder.Default
    private long todoCount = 0;

    @Builder.Default
    private long doneCount = 0;

    @Builder.Default
    private long runningCount = 0;

    @Builder.Default
    private long completedCount = 0;

    @Builder.Default
    private long myStartCount = 0;

    @Builder.Default
    private long terminatedCount = 0;

    @Builder.Default
    private long withdrawnCount = 0;

    @Builder.Default
    private long totalCount = 0;
}
