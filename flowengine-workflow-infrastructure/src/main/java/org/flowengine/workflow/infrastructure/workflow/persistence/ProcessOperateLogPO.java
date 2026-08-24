package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程操作日志持久化对象
 * 对应 fe_wf_operate_log 表
 *
 * 20260718-修复：log_id 字段并非真实数据库列，仅作为旧系统兼容性占位
 * 使用 @TableField(exist = false) 让 MyBatis-Plus 在 INSERT/UPDATE 时忽略该字段
 * 避免 "column 'log_id' of relation 'fe_wf_operate_log' does not exist" 异常
 */
@Data
@TableName("fe_wf_operate_log")
public class ProcessOperateLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 日志ID（兼容oa-jees…系统）
     * 20260718-非数据库列，仅在内存中持有，避免触发 log_id 列不存在异常
     */
    @TableField(exist = false)
    private String logId;

    /** 流程实例ID */
    private String processInstanceId;

    /** 步骤实例ID */
    private String stepInstanceId;

    /** 任务ID */
    private String taskId;

    /** 操作人ID */
    private String operator;

    /**
     * 20260718-修复：操作人名称字段在 fe_wf_operate_log 表中不存在
     * 数据库表只有 operator（账号），展示用姓名通过关联 sys_user 查询
     * 标记 exist=false 防止查询/插入时触发"列不存在"异常
     */
    @TableField(exist = false)
    private String operatorName;

    /**
     * 20260718-修复：操作类型字段在 fe_wf_operate_log 表中不存在（表中只有 action）
     * 标记 exist=false 防止查询时触发"列不存在"异常
     */
    @TableField(exist = false)
    private String operateType;

    /**
     * 20260718-修复：操作内容字段在 fe_wf_operate_log 表中不存在（表中只有 comment）
     * 标记 exist=false 防止查询时触发"列不存在"异常
     */
    @TableField(exist = false)
    private String operateContent;

    /** 动作（兼容） */
    private String action;

    /** 审批意见/备注 */
    private String comment;

    /**
     * 20260718-修复：审批结果字段在 fe_wf_operate_log 表中不存在
     * 标记 exist=false 防止查询时触发"列不存在"异常
     */
    @TableField(exist = false)
    private String approvalResult;

    /** 操作前状态 */
    private String beforeStatus;

    /** 操作后状态 */
    private String afterStatus;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** IP地址 */
    private String ipAddress;

    /** 用户代理 */
    private String userAgent;

    /** 扩展数据 */
    private String extraData;

    /** 创建人 */
    private String createBy;

    /**
     * 20260718-修复：删除标志字段在 fe_wf_operate_log 表中不存在
     * 原表设计无软删除字段（操作日志无需删除），该字段仅作历史兼容保留在内存中
     * 标记 exist=false 防止 LambdaQueryWrapper.eq(getDelFlag, 0) 触发"列不存在"异常
     */
    @TableField(exist = false)
    private Integer delFlag;
}
