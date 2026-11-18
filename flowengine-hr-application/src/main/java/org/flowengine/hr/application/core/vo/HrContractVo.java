package org.flowengine.hr.application.core.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.core.entity.HrContract;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 合同出参（契约 HrContract，types/api/hr/core.ts L151-161，extends HrDocBase）。
 * 20261117-chenweihua B4-T4：照 B2 HrPayrollRunVo / B3 HrRecruitDemandVo 先例——契约 createBy/createTime
 * 落实体公共列（@JsonIgnore），出参经本 VO 显式回填，否则前端单据创建人/时刻为空；
 * status 由实体 approvalStatus 承接（实体已加 @JsonProperty("status")，VO 同口径出 status 键）；
 * createTime/approvedTime 格式化 yyyy-MM-dd HH:mm:ss（契约字符串）；processInstanceId/approvedBy/approvalComment
 * 空串↔null 互映射（DB null → DTO 空串）；attachments JSON 整块文本经 JsonBlockSerializer 原位嵌入（契约 HrAttachment[]）；
 * revision 出参保留（照 B1，前端乐观锁修改必带）；remark 后端备注字段照实体透传口径保留。
 * 在 Controller 边界做 entity→VO 只读投影（应用服务/仓储签名不动，既有单测不受影响）。
 */
@Data
public class HrContractVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 单据状态（契约 status，实体 approvalStatus） */
    private String status;

    private String processInstanceId;

    private String approvedBy;

    /** 审批时间 yyyy-MM-dd HH:mm:ss（未审批 → 空串） */
    private String approvedTime;

    private String approvalComment;

    /** 创建人（契约 createBy，公共列显式回填） */
    private String createBy;

    /** 创建时刻 yyyy-MM-dd HH:mm:ss（契约 createTime，公共列显式回填） */
    private String createTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    private String type;

    private LocalDate signDate;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer signTimes;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    private String contractStatus;

    @JsonSerialize(using = JsonBlockSerializer.class)
    private String attachments;

    private Integer revision;

    private String remark;

    /** 实体 → VO（只读投影，无副作用） */
    public static HrContractVo from(HrContract e) {
        HrContractVo vo = new HrContractVo();
        vo.setId(e.getId());
        vo.setStatus(e.getApprovalStatus());
        vo.setProcessInstanceId(e.getProcessInstanceId() == null ? "" : e.getProcessInstanceId());
        vo.setApprovedBy(e.getApprovedBy() == null ? "" : e.getApprovedBy());
        vo.setApprovedTime(e.getApprovedTime() == null ? "" : e.getApprovedTime().format(DATETIME));
        vo.setApprovalComment(e.getApprovalComment() == null ? "" : e.getApprovalComment());
        vo.setCreateBy(e.getCreateBy());
        vo.setCreateTime(e.getCreateTime() == null ? null : e.getCreateTime().format(DATETIME));
        vo.setUserId(e.getUserId());
        vo.setType(e.getType());
        vo.setSignDate(e.getSignDate());
        vo.setStartDate(e.getStartDate());
        vo.setEndDate(e.getEndDate());
        vo.setSignTimes(e.getSignTimes());
        vo.setParentId(e.getParentId());
        vo.setContractStatus(e.getContractStatus());
        vo.setAttachments(e.getAttachments());
        vo.setRevision(e.getRevision());
        vo.setRemark(e.getRemark());
        return vo;
    }
}