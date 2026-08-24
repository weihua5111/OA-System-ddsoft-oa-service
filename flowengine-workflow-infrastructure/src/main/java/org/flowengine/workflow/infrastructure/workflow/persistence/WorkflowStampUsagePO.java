package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 印章使用记录持久化对象 - 对应 fe_workflow_stamp_usage 表
 */
@Data
@TableName("fe_workflow_stamp_usage")
public class WorkflowStampUsagePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 印章ID */
    @TableField("stamp_id")
    private Long stampId;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 步骤ID */
    @TableField("step_id")
    private String stepId;

    /** X坐标 */
    @TableField("stamp_x")
    private Integer stampX;

    /** Y坐标 */
    @TableField("stamp_y")
    private Integer stampY;

    /** 页码 */
    @TableField("stamp_page")
    private Integer stampPage;

    /** 使用人ID */
    @TableField("user_id")
    private Long userId;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;
}
