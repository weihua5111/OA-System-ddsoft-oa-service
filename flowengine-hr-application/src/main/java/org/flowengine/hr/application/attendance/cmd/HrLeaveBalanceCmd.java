package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 假期余额新增/修改入参（前端 HrLeaveBalance，types/api/hr/attendance.ts L54-62）。
 * 20261117-chenweihua：单位统一「天」（8 小时折算 1 天）；员工×类型×年度唯一（DB 部分唯一索引 +
 * 服务层前置校验中文提示）；userId/leaveTypeId/year 创建后不可迁移（账本归属防护，照 B0）。
 * reason 为调整原因（非 DTO 字段）：预留调用方成对写/专用端点消费（leave-balance.vue 客户端编排 /
 * T5 联动服务原子写），本服务纯 CRUD 不消费不落流水（20261117-chenweihua B1-T6 Minor-A，
 * 裁决红线：通用 CRUD 无副作用留痕，防成对写双份流水）。
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrLeaveBalanceCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 假期类型 hr_leave_type.id（创建必填，不可修改） */
    private Long leaveTypeId;

    /** 额度年度（创建必填，不可修改） */
    private Integer year;

    /** 年度额度（天；缺省 0；调整留痕由调用方成对写/专用端点承载，本服务不消费） */
    private BigDecimal quota;

    /** 已使用（天；缺省 0；调整留痕由调用方成对写/专用端点承载，本服务不消费） */
    private BigDecimal used;

    /** 审批中冻结（天；缺省 0；调整留痕由调用方成对写/专用端点承载，本服务不消费） */
    private BigDecimal frozen;

    /** 调整原因（预留调用方成对写/专用端点消费；非 DTO 字段，本服务纯 CRUD 不落流水） */
    private String reason;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
