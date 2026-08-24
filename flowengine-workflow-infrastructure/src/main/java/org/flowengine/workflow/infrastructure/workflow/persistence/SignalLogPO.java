package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信号事件日志持久化对象 - 对应 fe_wf_signal_log 表
 * <p>
 * 用于记录 Flowable 信号事件的发送、订阅与触发历史，
 * 支持流程间的异步信号交互与全局信号广播。
 *
 * @author 陈伟华 Backup Implementation
 * @since JDK 25
 */
@Data
@TableName("fe_wf_signal_log")
public class SignalLogPO {

    /**
     * 主键ID（数据库 sequence 自动生成：fe_wf_signal_log_id_seq）
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 信号名称（对应 BPMN 中 Signal 的 name 属性）
     */
    @TableField("signal_name")
    private String signalName;

    /**
     * 信号类型：execution=执行级信号, global=全局信号
     */
    @TableField("signal_type")
    private String signalType;

    /**
     * 触发来源：process_instance=流程实例, api=外部API, timer=定时器, event=事件监听
     */
    @TableField("source")
    private String source;

    /**
     * 关联流程实例ID（可为null，全局信号无实例绑定）
     */
    @TableField("process_instance_id")
    private String processInstanceId;

    /**
     * 关联执行ID（执行级信号的执行上下文）
     */
    @TableField("execution_id")
    private String executionId;

    /**
     * 关联任务ID（如信号由任务触发）
     */
    @TableField("task_id")
    private String taskId;

    /**
     * 流程定义Key
     */
    @TableField("proc_def_key")
    private String procDefKey;

    /**
     * 流程定义ID
     */
    @TableField("proc_def_id")
    private String procDefId;

    /**
     * 信号关联的元素ID（BPMN 中抛出信号的 Activity ID）
     */
    @TableField("element_id")
    private String elementId;

    /**
     * 信号关联的元素名称
     */
    @TableField("element_name")
    private String elementName;

    /**
     * 触发时间
     */
    @TableField("trigger_time")
    private LocalDateTime triggerTime;

    /**
     * 事件结果：triggered=触发成功, no_subscription=无订阅者, error=执行错误
     */
    @TableField("result")
    private String result;

    /**
     * 触发变量JSON（保存发送时携带的流程变量快照）
     */
    @TableField("variables_json")
    private String variablesJson;

    /**
     * 错误信息（result=error 时填充）
     */
    @TableField("error_message")
    private String errorMessage;

    /**
     * 触发人用户ID
     */
    @TableField("trigger_user_id")
    private String triggerUserId;

    /**
     * 触发人登录名
     */
    @TableField("trigger_login_name")
    private String triggerLoginName;

    /**
     * 触发人昵称
     */
    @TableField("trigger_nick_name")
    private String triggerNickName;

    /**
     * 备注/说明
     */
    @TableField("remark")
    private String remark;

    /**
     * 租户ID
     */
    @TableField("tenant_id")
    private String tenantId;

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
     * 删除标志：0-未删除, 1-已删除
     */
    @TableField("del_flag")
    private Integer delFlag;
}
