package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程实例定时提交持久化对象 - 对应 fe_wf_timing_submit 表
 * 用于存储定时提交的任务配置信息
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_timing_submit")
public class InstTimingSubmitPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 步骤ID */
    @TableField("step_id")
    private String stepId;

    /** 步骤实例ID */
    @TableField("step_instance_id")
    private String stepInstanceId;

    /** 定时提交时间 */
    @TableField("submit_time")
    private LocalDateTime submitTime;

    /** 任务ID */
    @TableField("task_id")
    private String taskId;

    /** 提交人 */
    @TableField("submit_user")
    private String submitUser;

    /** 提交状态: 0-待执行, 1-已执行, 2-已取消 */
    @TableField("status")
    private Integer status;

    /** 表单数据JSON */
    @TableField("form_data")
    private String formData;

    /** 备注 */
    @TableField("remark")
    private String remark;

    /** 租户ID */
    @TableField("tenant_id")
    private Long tenantId;

    /** 创建人 */
    @TableField("create_by")
    private String createBy;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField("update_by")
    private String updateBy;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;
}
