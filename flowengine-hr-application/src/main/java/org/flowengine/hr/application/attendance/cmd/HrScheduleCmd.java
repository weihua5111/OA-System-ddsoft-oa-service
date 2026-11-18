package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 排班新增/修改入参（前端 HrSchedule，types/api/hr/attendance.ts L29-34）。
 * 20261117-chenweihua：契约 date 字段映射实体 workDate 列（date 为 SQL 类型名，schema COMMENT 口径）；
 * userId 创建后不可迁移（照 B0 归属防护）；同 (userId,workDate) 唯一性服务层收敛（审查 Issue5）；
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrScheduleCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 排班日期 yyyy-MM-dd（契约 date，创建必填） */
    private String date;

    /** 当日班次 hr_shift.id（创建必填） */
    private Long shiftId;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
