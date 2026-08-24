package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程开始事件抄送配置 - 对应 fe_wf_start_event_cc 表
 *
 * <p>20260723-新增：流程定义里"开始事件"配置的抄送人。
 * 流程启动成功后按此表抄送。</p>
 */
@Data
@TableName("fe_wf_start_event_cc")
public class StartEventCcPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID（proc_id） */
    @TableField("proc_id")
    private String procId;

    /** 被抄送人ID */
    @TableField("cc_user_id")
    private String ccUserId;

    /** 被抄送人姓名（冗余展示） */
    @TableField("cc_user_name")
    private String ccUserName;

    /** 操作人 */
    @TableField("operator")
    private String operator;

    /** 抄送意见 */
    @TableField("opinion")
    private String opinion;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableLogic
    @TableField("del_flag")
    private Integer delFlag;
}