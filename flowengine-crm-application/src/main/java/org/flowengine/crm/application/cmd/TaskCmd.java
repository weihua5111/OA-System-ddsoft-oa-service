package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 任务新增/修改入参。
 * HTTP 边界用独立命令对象而非直接绑领域实体——
 * 契约要求前端不提交审计列（createBy/createTime/updateBy/updateTime/delFlag/tenantId/version），
 * 直接绑实体会让这些列被前端随意覆写。
 */
@Data
public class TaskCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 修改时必填 */
    private Long id;

    private String taskNo;

    private String title;

    private String taskType;

    private String bizType;

    private Long bizId;

    private String bizName;

    /**
     * 关联项目 ID（20261206-chenweihua）：任务与项目「关联即绑定」，
     * 绑定后项目页任务列表能看到这条 CRM 任务；不传表示解除绑定。
     */
    private Long projectId;

    private String status;

    private LocalDateTime startTime;

    private LocalDateTime deadline;

    private LocalDateTime finishTime;

    private String content;

    private String result;

    private Long creatorId;

    private String creatorName;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String remark;

    /**
     * 紧要程度（原型文案）：重要 / 普通 / 重要且紧急。
     * 四字段只存储与展示，不做定时推送。
     */
    private String priority;

    /** 参与人员 jsonb 文本 [{userId,name}]（前端提交前已序列化，同 customer.team 口径） */
    private String participants;

    /** 任务提醒时机（原型文案）：准时 / 提前 / 延后 */
    private String remindType;

    /** 提醒方式（原型文案）：系统消息 / 邮件通知 / 短信通知 */
    private String remindWay;
}
