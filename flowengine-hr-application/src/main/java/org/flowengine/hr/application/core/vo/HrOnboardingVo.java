package org.flowengine.hr.application.core.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 入职单出参（契约 HrOnboarding，types/api/hr/core.ts L108-121，extends HrDocBase）。
 * 20261117-chenweihua B4-T4：照 B2/B3 VO 先例回填 createBy/createTime 审计公共列（实体 @JsonIgnore）；
 * status 由 approvalStatus 承接；checklist/attachments JSON 整块出参；空串↔null 互映射；revision/remark 保留。
 * Controller 边界 entity→VO 只读投影（应用服务/仓储签名不动）。
 */
@Data
public class HrOnboardingVo implements Serializable {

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
    private Long candidateId;
    private String name;
    private String phone;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long levelId;
    private LocalDate plannedEntryDate;
    private String employeeNo;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;
    private Integer probationMonths;
    private BigDecimal salary;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String checklist;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String attachments;
    private Integer revision;
    private String remark;

    public static HrOnboardingVo from(HrOnboarding e) {
        HrOnboardingVo vo = new HrOnboardingVo();
        vo.setId(e.getId());
        vo.setStatus(e.getApprovalStatus());
        vo.setProcessInstanceId(e.getProcessInstanceId() == null ? "" : e.getProcessInstanceId());
        vo.setApprovedBy(e.getApprovedBy() == null ? "" : e.getApprovedBy());
        vo.setApprovedTime(e.getApprovedTime() == null ? "" : e.getApprovedTime().format(DATETIME));
        vo.setApprovalComment(e.getApprovalComment() == null ? "" : e.getApprovalComment());
        vo.setCreateBy(e.getCreateBy());
        vo.setCreateTime(e.getCreateTime() == null ? null : e.getCreateTime().format(DATETIME));
        vo.setCandidateId(e.getCandidateId());
        vo.setName(e.getName());
        vo.setPhone(e.getPhone());
        vo.setDeptId(e.getDeptId());
        vo.setPostId(e.getPostId());
        vo.setLevelId(e.getLevelId());
        vo.setPlannedEntryDate(e.getPlannedEntryDate());
        vo.setEmployeeNo(e.getEmployeeNo());
        vo.setUserId(e.getUserId());
        vo.setProbationMonths(e.getProbationMonths());
        vo.setSalary(e.getSalary());
        vo.setChecklist(e.getChecklist());
        vo.setAttachments(e.getAttachments());
        vo.setRevision(e.getRevision());
        vo.setRemark(e.getRemark());
        return vo;
    }
}