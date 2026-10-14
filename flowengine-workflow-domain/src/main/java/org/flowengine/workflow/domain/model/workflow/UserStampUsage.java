package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户印章使用记录领域模型 - 对应 fe_wf_stamp_usage 表
 * <p>
 * 字段与 {@code UserStampUsagePO} 逐字同名同序。
 * <p>
 * 与 {@link WorkflowStampUsage}（fe_workflow_stamp_usage）是两张表：后者按流程实例+步骤+坐标记录盖章位置，
 * 本模型按「业务类型 + 业务ID」记录印章被哪个业务单据引用过，二者语义不同，不可合并。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserStampUsage {

    /** 主键 */
    private Long id;

    /** 印章ID */
    private Long stampId;

    /** 业务类型: contract/flow_instance/attachment */
    private String businessType;

    /** 业务ID */
    private String businessId;

    /** 用户ID */
    private String userId;

    /** 使用时间 */
    private LocalDateTime useTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
