package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程催办持久化对象 - 对应 oa_instinfo_urge 表
 */
@Data
@TableName("fe_wf_inst_urge")
public class InstUrgePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 催办人ID */
    private String fromUserId;

    /** 被催办人ID */
    private String toUserId;

    /** 被催办人ID列表（逗号分隔，兼容oa-jees…系统） */
    private String userIds;

    /** 催办消息内容 */
    private String message;

    /** 操作人（兼容） */
    private String operator;

    /** 催办时间 */
    private LocalDateTime urgeTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 任务ID */
    private String taskId;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableLogic
    private Integer delFlag;
}
