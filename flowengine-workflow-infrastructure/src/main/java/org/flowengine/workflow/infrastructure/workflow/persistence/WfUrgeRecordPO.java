package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 催办记录持久化对象 - 对应 fe_wf_urge_record 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_urge_record")
public class WfUrgeRecordPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 记录ID */
    private String recordId;

    /** 流程实例ID */
    private String instId;

    /** 流程定义ID */
    private String procId;

    /** 流程定义Key */
    private String procKey;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 任务ID */
    private String taskId;

    /** 催办人ID */
    private String urgeUserId;

    /** 催办人姓名 */
    private String urgeUserName;

    /** 被催办人ID */
    private String targetUserId;

    /** 被催办人昵称 */
    private String targetUserName;

    /** 催办类型: SINGLE-单独催办, ALL-催办全部 */
    private String urgeType;

    /** 催办备注 */
    private String urgeRemark;

    /** 催办时间 */
    private LocalDateTime urgeTime;

    /** 结果码: SUCCESS, FAILED, SKIPPED */
    private String resultCode;

    /** 结果消息 */
    private String resultMsg;

    /** 关联通知ID */
    private String notifyId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    // ==================== 兼容oa-jees…系统的方法 ====================

    /** 兼容oa-jees…系统 */
    public String getUrgeUser() {
        return this.urgeUserId;
    }

    /** 兼容oa-jees…系统 */
    public void setUrgeUser(String urgeUser) {
        this.urgeUserId = urgeUser;
    }

    /** 兼容oa-jees…系统 */
    public String getToUser() {
        return this.targetUserId;
    }

    /** 兼容oa-jees…系统 */
    public void setToUser(String toUser) {
        this.targetUserId = toUser;
    }
}
