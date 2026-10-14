package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 角标领域模型 - 对应 fe_workflow_badge 表
 * <p>
 * 字段与 {@code WorkflowBadgePO} 逐字同名同序。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowBadge {

    /** 主键 */
    private Long id;

    /** 流程定义ID */
    private String procId;

    /** 用户ID */
    private Long userId;

    /** 待办数量 */
    private Integer todoCount;

    /** 已办数量 */
    private Integer doneCount;

    /** 抄送数量 */
    private Integer ccCount;

    /** 总数量 */
    private Integer totalCount;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
