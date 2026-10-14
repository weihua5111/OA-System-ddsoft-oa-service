package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 书签领域模型 - 对应 fe_workflow_bookmark 表
 * <p>
 * 字段与 {@code WorkflowBookmarkPO} 逐字同名同序。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowBookmark {

    /** 主键 */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 流程定义ID */
    private String procId;

    /** 用户ID */
    private Long userId;

    /** 书签名称 */
    private String bookmarkName;

    /** 书签URL */
    private String bookmarkUrl;

    /** 书签类型: FLOW/PROCESS/FORM */
    private String bookmarkType;

    /** 描述 */
    private String description;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
