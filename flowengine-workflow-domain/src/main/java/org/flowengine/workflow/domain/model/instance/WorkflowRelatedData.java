package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 关联数据领域模型（对应 fe_workflow_related_data 表）
 * <p>
 * 字段与 {@code WorkflowRelatedDataPO} 逐字同名同序，不做任何改名。
 * 与 {@link InstRelatedData} 不是同一张表（后者对应 fe_wf_inst_related_data），二者不可合并。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowRelatedData {

    /** 主键 */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 数据类型: FLOW/BOOKMARK/ATTACHMENT/OTHER */
    private String dataType;

    /** 数据键 */
    private String dataKey;

    /** 数据值(JSON) */
    private String dataValue;

    /** 创建人 */
    private Long createUser;

    /** 创建时间 */
    private LocalDateTime createTime;
}
