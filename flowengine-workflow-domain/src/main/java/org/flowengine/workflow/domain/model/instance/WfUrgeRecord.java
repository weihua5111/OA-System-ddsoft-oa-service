package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 催办记录领域模型 - 对应 fe_wf_urge_record 表。
 *
 * <p>AD-002 第七批（UrgeApplicationService 注入端口化）新增：
 * 字段与 {@code WfUrgeRecordPO} 逐字同名同序（21 字段），含非规范拼写不做改名。
 * PO 上的 oa-jeep 兼容别名访问器（getUrgeUser/getToUser 等）不是持久化字段，
 * 本模型不携带；当前调用方与转换器均只消费真实字段。
 *
 * <p><b>与 {@link InstUrge} 刻意分立</b>：后者对应 fe_wf_inst_urge 表，
 * 与本模型的 fe_wf_urge_record 是两张不同的表，不可互换。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WfUrgeRecord {

    /** 主键 */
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
}