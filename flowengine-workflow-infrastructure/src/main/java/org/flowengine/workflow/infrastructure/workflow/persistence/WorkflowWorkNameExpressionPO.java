package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 工作名称表达式持久化对象 - 对应 fe_workflow_work_name_expression 表
 */
@Data
@TableName("fe_workflow_work_name_expression")
public class WorkflowWorkNameExpressionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 表达式文本 */
    @TableField("expression_text")
    private String expressionText;

    /** 表达式名称 */
    @TableField("expression_name")
    private String expressionName;

    /** 是否默认 */
    @TableField("is_default")
    private Boolean isDefault;

    /** 创建人 */
    @TableField("create_user")
    private Long createUser;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
