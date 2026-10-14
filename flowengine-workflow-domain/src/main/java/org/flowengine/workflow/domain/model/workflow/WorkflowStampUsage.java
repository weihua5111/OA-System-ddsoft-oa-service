package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 印章使用记录领域模型 - 对应 fe_workflow_stamp_usage 表
 * <p>
 * 字段与 {@code WorkflowStampUsagePO} 逐字同名同序。
 * <p>
 * 与 {@link WorkflowStamp}（fe_workflow_stamp）不是同一张表：本表记录"某次盖章落在哪个实例的哪个步骤的哪个坐标"，
 * 印章主数据在 fe_workflow_stamp，二者不可合并成同一个模型。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowStampUsage {

    /** 主键 */
    private Long id;

    /** 印章ID */
    private Long stampId;

    /** 流程实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** X坐标 */
    private Integer stampX;

    /** Y坐标 */
    private Integer stampY;

    /** 页码 */
    private Integer stampPage;

    /** 使用人ID */
    private Long userId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
