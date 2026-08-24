package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 定时提交记录实体
 * 用于保存用户设置的定时提交流程任务
 */
@Data
@TableName("flow_timing_submit")
public class TimingSubmitPO {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 流程实例ID
     */
    @TableField("inst_id")
    private String instId;

    /**
     * 任务ID
     */
    @TableField("task_id")
    private String taskId;

    /**
     * 步骤ID
     */
    @TableField("step_id")
    private String stepId;

    /**
     * 流程定义ID
     */
    @TableField("proc_id")
    private String procId;

    /**
     * 提交人用户ID
     */
    @TableField("user_id")
    private String userId;

    /**
     * 提交人登录名
     */
    @TableField("login_name")
    private String loginName;

    /**
     * 审批意见
     */
    @TableField("opinion")
    private String opinion;

    /**
     * 提交结果: pass=通过, reject=驳回
     */
    @TableField("result")
    private String result;

    /**
     * 定时提交时间
     */
    @TableField("submit_time")
    private LocalDateTime submitTime;

    /**
     * 状态: pending=待执行, executing=执行中, completed=已完成, cancelled=已取消, failed=失败
     */
    @TableField("status")
    private String status;

    /**
     * 执行时间
     */
    @TableField("execute_time")
    private LocalDateTime executeTime;

    /**
     * 失败原因
     */
    @TableField("fail_reason")
    private String failReason;

    /**
     * 重试次数
     */
    @TableField("retry_count")
    private Integer retryCount;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 租户ID
     */
    @TableField("tenant_id")
    private String tenantId;

    /**
     * 删除标志: 0=未删除, 1=已删除
     */
    @TableField("del_flag")
    private Integer delFlag;
}
