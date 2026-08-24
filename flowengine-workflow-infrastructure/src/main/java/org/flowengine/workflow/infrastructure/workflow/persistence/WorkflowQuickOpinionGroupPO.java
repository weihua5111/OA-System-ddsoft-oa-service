package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 快捷意见分组持久化对象 - 对应 fe_workflow_quick_opinion_group 表
 */
@Data
@TableName("fe_workflow_quick_opinion_group")
public class WorkflowQuickOpinionGroupPO {

    @TableId(type = IdType.ASSIGN_ID)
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
