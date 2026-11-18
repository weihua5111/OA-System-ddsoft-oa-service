package org.flowengine.hr.application.attendance.vo;

import lombok.Data;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * 假勤单据出参（契约 HrAttRequest，types/api/hr/attendance.ts L75-87，extends HrDocBase）。
 * 20261117-chenweihua B4-T4：照 B2/B3 VO 先例回填 createBy/createTime 审计公共列（实体 @JsonIgnore）——
 * request.vue 列表按 createTime.localeCompare 排序，缺则 TypeError；status 由 approvalStatus 承接；
 * startTime/endTime/approvedTime 格式化 yyyy-MM-dd HH:mm:ss（契约字符串）；attachments JSON 整块出参；
 * 空串↔null 互映射；revision/remark 保留。Controller 边界只读投影。
 */
@Data
public class HrAttRequestVo implements Serializable {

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
    private String kind;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long leaveTypeId;
    private String startTime;
    private String endTime;
    private BigDecimal hours;
    private String reason;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long agentId;
    private BigDecimal overtimeRate;
    private Boolean compensatory;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String attachments;
    private Integer revision;
    private String remark;

    public static HrAttRequestVo from(HrAttRequest e) {
        HrAttRequestVo vo = new HrAttRequestVo();
        vo.setId(e.getId());
        vo.setStatus(e.getApprovalStatus());
        vo.setProcessInstanceId(e.getProcessInstanceId() == null ? "" : e.getProcessInstanceId());
        vo.setApprovedBy(e.getApprovedBy() == null ? "" : e.getApprovedBy());
        vo.setApprovedTime(e.getApprovedTime() == null ? "" : e.getApprovedTime().format(DATETIME));
        vo.setApprovalComment(e.getApprovalComment() == null ? "" : e.getApprovalComment());
        vo.setCreateBy(e.getCreateBy());
        vo.setCreateTime(e.getCreateTime() == null ? null : e.getCreateTime().format(DATETIME));
        vo.setKind(e.getKind());
        vo.setUserId(e.getUserId());
        vo.setLeaveTypeId(e.getLeaveTypeId());
        vo.setStartTime(e.getStartTime() == null ? "" : e.getStartTime().format(DATETIME));
        vo.setEndTime(e.getEndTime() == null ? "" : e.getEndTime().format(DATETIME));
        vo.setHours(e.getHours());
        vo.setReason(e.getReason());
        vo.setAgentId(e.getAgentId());
        vo.setOvertimeRate(e.getOvertimeRate());
        vo.setCompensatory(e.getCompensatory());
        vo.setAttachments(e.getAttachments());
        vo.setRevision(e.getRevision());
        vo.setRemark(e.getRemark());
        return vo;
    }
}