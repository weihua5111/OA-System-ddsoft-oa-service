package org.flowengine.workflow.domain.model.opinion;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 快捷意见领域模型 - 对应 fe_workflow_quick_opinion 表
 * <p>
 * 字段与 {@code WorkflowQuickOpinionPO} 逐字同名同序。
 * <p>
 * 与 {@link Opinion}（fe_wf_opinion，流程办理意见正文，带 instId/stepId 定位）是完全不同的实体：
 * 本模型是用户预存的常用意见短语，不属于任何流程实例，通过 groupId 指向
 * {@link QuickOpinionGroup}。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuickOpinion {

    /** 主键 */
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 分组ID */
    private Long groupId;

    /** 意见文本 */
    private String opinionText;

    /** 排序 */
    private Integer sortOrder;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
