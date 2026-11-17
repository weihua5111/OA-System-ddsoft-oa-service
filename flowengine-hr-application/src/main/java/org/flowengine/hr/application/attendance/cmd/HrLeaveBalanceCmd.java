package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 假期余额新增/修改入参（前端 HrLeaveBalance，types/api/hr/attendance.ts L54-62）。
 * 20261117-chenweihua：单位统一「天」（8 小时折算 1 天）；员工×类型×年度唯一（DB 部分唯一索引 +
 * 服务层前置校验中文提示）；userId/leaveTypeId/year 创建后不可迁移（账本归属防护，照 B0）。
 * reason 为调整原因（非 DTO 字段）：quota/used/frozen 调整必留痕，落 leaveBalanceLog.remark
 * （前后值/原因/操作人，简报留痕纪律）；freeze/unfreeze 写路径 T5 建，本任务调整端点留痕即可。
 * 修改必带 revision。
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

    /** 年度额度（天；缺省 0；调整必留痕） */
    private BigDecimal quota;

    /** 已使用（天；缺省 0；调整必留痕） */
    private BigDecimal used;

    /** 审批中冻结（天；缺省 0；调整必留痕） */
    private BigDecimal frozen;

    /** 调整原因（落账本 remark 留痕；非 DTO 字段，简报留痕纪律要求） */
    private String reason;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer revision;
}
