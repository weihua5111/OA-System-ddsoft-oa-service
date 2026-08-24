package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程退回持久化对象 - 对应 oa_instinfo_back 表
 */
@Data
@TableName("fe_wf_inst_back")
public class InstBackPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 实例ID */
    private String instId;

    /** 退回步骤ID */
    private String fromStepId;

    /** 退回步骤名称 */
    private String fromStepName;

    /** 退回人ID */
    private String fromUserId;

    /** 被退回步骤ID */
    private String toStepId;

    /** 被退回步骤名称 */
    private String toStepName;

    /** 被退回人ID */
    private String toUserId;

    /** 退回时间 */
    private LocalDateTime backTime;

    /** 退回后任务ID */
    private String toTaskId;

    /** 退回意见 */
    private String opinion;

    /** 退回类型 */
    private Integer backType;

    /** 退回人姓名 */
    private String fromUserName;

    /** 被退回人姓名 */
    private String toUserName;

    /** 创建时间 */
    private LocalDateTime createTime;
}
