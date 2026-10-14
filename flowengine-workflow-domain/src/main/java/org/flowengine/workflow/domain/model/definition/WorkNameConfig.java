package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 工作名称配置领域模型 - 对应 fe_wf_work_name_config 表
 * <p>
 * 字段与 {@code WorkNameConfigPO} 逐字同名同序。
 * <p>
 * 与 {@link WorkNameExpression}（对应 fe_workflow_work_name_expression 表）是
 * 不同的持久化实体：本模型承载「自动编号 + 工作名称表达式」的 upsert 配置，
 * 后者承载多条命名表达式记录，字段与语义均不相同。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkNameConfig {

    /** 主键 */
    private Long id;

    /** 流程ID */
    private String procId;

    /** 自动编号起始值 */
    private Integer autoBeginNumber;

    /** 自动编号长度 */
    private Integer autoNumberLength;

    /** 工作名称表达式 */
    private String workNameExpression;

    /** 当前最大编号 */
    private Integer maxNumber;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
