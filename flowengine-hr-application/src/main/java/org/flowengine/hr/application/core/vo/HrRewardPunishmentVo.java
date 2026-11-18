package org.flowengine.hr.application.core.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 奖惩出参（契约 HrRewardPunishment，types/api/hr/core.ts L163-172，extends HrDocBase）。
 * 20261117-chenweihua B4-T4：照 B2/B3 VO 先例回填 createBy/createTime 审计公共列（实体 @JsonIgnore）；
 * status 由 approvalStatus 承接（奖惩无专用 action 端点，前端走通用 update，status 出参必对齐）；
 * attachments JSON 整块出参；空串↔null 互映射；revision/remark 保留。Controller 边界只读投影。
 */
@Data
public class HrRewardPunishmentVo implements Serializable {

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
    private String kind;
    private String category;
    private BigDecimal amount;
    private String level;
    private String reason;
    private LocalDate effectDate;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String attachments;
    private Integer revision;
    private String remark;

    public static HrRewardPunishmentVo from(HrRewardPunishment e) {
        HrRewardPunishmentVo vo = new HrRewardPunishmentVo();
        vo.setId(e.getId());
        vo.setStatus(e.getApprovalStatus());
        vo.setProcessInstanceId(e.getProcessInstanceId() == null ? "" : e.getProcessInstanceId());
        vo.setApprovedBy(e.getApprovedBy() == null ? "" : e.getApprovedBy());
        vo.setApprovedTime(e.getApprovedTime() == null ? "" : e.getApprovedTime().format(DATETIME));
        vo.setApprovalComment(e.getApprovalComment() == null ? "" : e.getApprovalComment());
        vo.setCreateBy(e.getCreateBy());
        vo.setCreateTime(e.getCreateTime() == null ? null : e.getCreateTime().format(DATETIME));
        vo.setUserId(e.getUserId());
        vo.setKind(e.getKind());
        vo.setCategory(e.getCategory());
        vo.setAmount(e.getAmount());
        vo.setLevel(e.getLevel());
        vo.setReason(e.getReason());
        vo.setEffectDate(e.getEffectDate());
        vo.setAttachments(e.getAttachments());
        vo.setRevision(e.getRevision());
        vo.setRemark(e.getRemark());
        return vo;
    }
}