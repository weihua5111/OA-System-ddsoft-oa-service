package org.flowengine.hr.application.core.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 异动单出参（契约 HrTransfer，types/api/hr/core.ts L132-139，extends HrDocBase）。
 * 20261117-chenweihua B4-T4：照 B2/B3 VO 先例回填 createBy/createTime 审计公共列（实体 @JsonIgnore）；
 * status 由 approvalStatus 承接；before/after 由实体 beforeData/afterData JSON 整块承接（契约 before/after 对象）；
 * types JSON 整块出参；空串↔null 互映射；revision/remark 保留。Controller 边界只读投影。
 */
@Data
public class HrTransferVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String status;
    private String processInstanceId;
    private String approvedBy;
    private String approvedTime;
    private String approvalComment;
    private String createBy;
    private String createTime;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String types;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String before;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String after;
    private LocalDate effectDate;
    private String reason;
    private Integer revision;
    private String remark;

    public static HrTransferVo from(HrTransfer e) {
        HrTransferVo vo = new HrTransferVo();
        vo.setId(e.getId());
        vo.setStatus(e.getApprovalStatus());
        vo.setProcessInstanceId(e.getProcessInstanceId() == null ? "" : e.getProcessInstanceId());
        vo.setApprovedBy(e.getApprovedBy() == null ? "" : e.getApprovedBy());
        vo.setApprovedTime(e.getApprovedTime() == null ? "" : e.getApprovedTime().format(DATETIME));
        vo.setApprovalComment(e.getApprovalComment() == null ? "" : e.getApprovalComment());
        vo.setCreateBy(e.getCreateBy());
        vo.setCreateTime(e.getCreateTime() == null ? null : e.getCreateTime().format(DATETIME));
        vo.setUserId(e.getUserId());
        vo.setTypes(e.getTypes());
        vo.setBefore(e.getBeforeData());
        vo.setAfter(e.getAfterData());
        vo.setEffectDate(e.getEffectDate());
        vo.setReason(e.getReason());
        vo.setRevision(e.getRevision());
        vo.setRemark(e.getRemark());
        return vo;
    }
}