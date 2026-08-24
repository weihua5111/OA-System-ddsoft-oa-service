package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 快捷意见持久化对象 - 对应 fe_workick_opinion 表
 */
@Data
@TableName("fe_workflow_quick_opinion")
public class WorkflowQuickOpinionPO {

    @TableId(type = IdType.ASSIGN_ID)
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
