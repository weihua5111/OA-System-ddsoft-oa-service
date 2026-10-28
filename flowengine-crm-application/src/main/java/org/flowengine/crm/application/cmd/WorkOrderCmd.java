package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 工单新增/修改入参。
 * 20261026-chenweihua：HTTP 边界用独立命令对象而非直接绑领域实体——
 * 契约要求前端不提交审计列（createBy/createTime/updateBy/updateTime/delFlag/tenantId/version），
 * 直接绑实体会让这些列被前端随意覆写。
 */
@Data
public class WorkOrderCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 修改时必填 */
    private Long id;

    private String orderNo;

    private String title;

    private String orderType;

    private Long customerId;

    private String customerName;

    private Long contactId;

    private String contactName;

    private String status;

    private String priority;

    private String content;

    private String processResult;

    private Long handlerId;

    private String handlerName;

    private Long creatorId;

    private String creatorName;

    private Long deptId;

    private LocalDateTime finishTime;

    private String remark;
}
