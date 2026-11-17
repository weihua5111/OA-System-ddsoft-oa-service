package org.flowengine.hr.application.payroll.vo;

import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;

import java.io.Serial;
import java.io.Serializable;
import java.time.format.DateTimeFormatter;

/**
 * 薪酬核算单出参（契约 HrPayrollRun，types/api/hr/payroll.ts L73-82）。
 * 20261117-chenweihua：T2 报告 §7.1 口径——契约 createBy/createTime 落实体公共列（@JsonIgnore），
 * 出参必须经本 VO 显式回填，否则前端列表创建人/时刻为空；createTime 格式化 yyyy-MM-dd HH:mm:ss（契约字符串）。
 * 空串↔null 互映射（T1 COMMENT）：paidTime/processInstanceId DB null → DTO 空串。
 * scopeDeptIds JSON 整块文本原样出参（照 T2 String 整块读写口径）；revision 出参保留（照 B1）；
 * voucher 为后端字段（FR-PAY-08），冻结 DTO 不含，出参契约不扩字段。
 */
@Data
public class HrPayrollRunVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 主键（字符串出参防前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 核算月份 yyyy-MM */
    private String month;

    /** 核算范围部门 id 数组 JSON 文本（契约 scopeDeptIds） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String scopeDeptIds;

    /** 状态机 draft/calculated/approved/paid/archived */
    private String status;

    /** 审批流程实例 id（审批预留；null → 空串） */
    private String processInstanceId;

    /** 创建人（契约 createBy，公共列显式回填） */
    private String createBy;

    /** 创建时刻 yyyy-MM-dd HH:mm:ss（契约 createTime，公共列显式回填） */
    private String createTime;

    /** 发放时刻 yyyy-MM-dd HH:mm:ss（未发放 → 空串） */
    private String paidTime;

    /** 乐观锁版本号（出参保留，照 B1；写经 T5 核算服务） */
    private Integer revision;

    /** 备注 */
    private String remark;

    /** 实体 → VO（只读投影，无副作用） */
    public static HrPayrollRunVo from(HrPayrollRun entity) {
        HrPayrollRunVo vo = new HrPayrollRunVo();
        vo.setId(entity.getId());
        vo.setMonth(entity.getMonth());
        vo.setScopeDeptIds(entity.getScopeDeptIds());
        vo.setStatus(entity.getStatus());
        vo.setProcessInstanceId(entity.getProcessInstanceId() == null ? "" : entity.getProcessInstanceId());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime() == null ? null : entity.getCreateTime().format(DATETIME));
        vo.setPaidTime(entity.getPaidTime() == null ? "" : entity.getPaidTime().format(DATETIME));
        vo.setRevision(entity.getRevision());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}
