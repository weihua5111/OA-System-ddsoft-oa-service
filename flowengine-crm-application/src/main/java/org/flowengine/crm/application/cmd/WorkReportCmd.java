package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 工作报告新增/修改入参。
 * 20261026-chenweihua：HTTP 边界用独立命令对象而非直接绑领域实体——
 * 契约要求前端不提交审计列（createBy/createTime/updateBy/updateTime/delFlag/tenantId/version），
 * 直接绑实体会让这些列被前端随意覆写。
 */
@Data
public class WorkReportCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 修改时必填 */
    private Long id;

    private String reportNo;

    private String reportType;

    private String title;

    private String content;

    private String workSummary;

    private String workPlan;

    private Long submitterId;

    private String submitterName;

    private Long deptId;

    /** 接收人 id（BP-13：「提交给我的」这一档要按它过滤） */
    private Long recipientId;

    /** 接收人姓名 */
    private String recipientName;

    private LocalDateTime submitTime;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private String status;

    private String remark;
}
