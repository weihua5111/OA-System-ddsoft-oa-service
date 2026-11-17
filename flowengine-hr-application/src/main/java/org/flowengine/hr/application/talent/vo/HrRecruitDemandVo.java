package org.flowengine.hr.application.talent.vo;

import lombok.Data;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 招聘需求出参（契约 HrRecruitDemand，types/api/hr/talent.ts L5-17）。
 * 20261117-chenweihua：B3-T2 审查 Minor-4 承接（照 B2 HrPayrollRunVo 先例）——契约 createBy/createTime
 * 落实体公共列（@JsonIgnore），出参必须经本 VO 显式回填，否则前端列表创建人/时刻为空；
 * createTime 格式化 yyyy-MM-dd HH:mm:ss（契约字符串）。
 * 空串↔null 互映射（T1 COMMENT）：processInstanceId DB null → DTO 空串；overReason 空串原样透传。
 * revision 出参保留（照 B1，前端乐观锁修改必带）；remark 后端备注字段照实体透传口径保留。
 */
@Data
public class HrRecruitDemandVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 主键（字符串出参防前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 用人部门 sys_dept.dept_id（契约 deptId，字符串出参） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 招聘岗位 sys_post.post_id（契约 postId，字符串出参） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 需求人数（契约 headcount） */
    private Integer headcount;

    /** 期望到岗截止日 yyyy-MM-dd（契约 deadline） */
    private LocalDate deadline;

    /** 招聘原因（契约 reason） */
    private String reason;

    /** 超编特批说明（契约 overReason，空串原样透传） */
    private String overReason;

    /** 状态机 draft/pending/recruiting/closed */
    private String status;

    /** 审批流程实例 id（审批预留；null → 空串） */
    private String processInstanceId;

    /** 创建人（契约 createBy，公共列显式回填） */
    private String createBy;

    /** 创建时刻 yyyy-MM-dd HH:mm:ss（契约 createTime，公共列显式回填） */
    private String createTime;

    /** 乐观锁版本号（出参保留，照 B1；修改必带） */
    private Integer revision;

    /** 备注 */
    private String remark;

    /** 实体 → VO（只读投影，无副作用） */
    public static HrRecruitDemandVo from(HrRecruitDemand entity) {
        HrRecruitDemandVo vo = new HrRecruitDemandVo();
        vo.setId(entity.getId());
        vo.setDeptId(entity.getDeptId());
        vo.setPostId(entity.getPostId());
        vo.setHeadcount(entity.getHeadcount());
        vo.setDeadline(entity.getDeadline());
        vo.setReason(entity.getReason());
        vo.setOverReason(entity.getOverReason());
        vo.setStatus(entity.getStatus());
        vo.setProcessInstanceId(entity.getProcessInstanceId() == null ? "" : entity.getProcessInstanceId());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime() == null ? null : entity.getCreateTime().format(DATETIME));
        vo.setRevision(entity.getRevision());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}
