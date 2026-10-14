package org.flowengine.workflow.domain.model.opinion;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 快捷意见分组领域模型 - 对应 fe_workflow_quick_opinion_group 表
 * <p>
 * 字段与 {@code WorkflowQuickOpinionGroupPO} 逐字同名同序。
 * <p>
 * 与 {@link QuickOpinion} 是两张表：本模型一行 = 一个意见分组（用户自建或系统默认），
 * QuickOpinion 一行 = 分组下的一条意见短语。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuickOpinionGroup {

    /** 主键 */
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 分组名称 */
    private String groupName;

    /** 排序 */
    private Integer sortOrder;

    /** 创建时间 */
    private LocalDateTime createTime;
}
