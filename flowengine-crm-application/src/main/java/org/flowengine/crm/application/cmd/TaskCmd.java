package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 任务新增/修改入参。
 * 20261026-chenweihua：HTTP 边界用独立命令对象而非直接绑领域实体——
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
}
