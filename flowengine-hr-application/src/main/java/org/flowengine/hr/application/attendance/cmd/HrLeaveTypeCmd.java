package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 假期类型新增/修改入参（前端 HrLeaveType，types/api/hr/attendance.ts L44-52）。
 * 20261117-chenweihua：payRatio 计薪比例 0~1（病假 0.6 为演示制度值）；minUnit 白名单 halfDay/hour；
 * annualQuota 仅年假 true（调休额度由加班折算写入，T5）；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrLeaveTypeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 假期名称（创建必填） */
    private String name;

    /** 是否带薪（缺省 true；事假 false） */
    private Boolean paid;

    /** 计薪比例 0~1（缺省 1） */
    private BigDecimal payRatio;

    /** 最小请假单位：halfDay 半天 / hour 小时（缺省 halfDay） */
    private String minUnit;

    /** 是否需证明材料（缺省 false） */
    private Boolean needAttachment;

    /** 是否走年度额度账本（缺省 false；仅年假 true） */
    private Boolean annualQuota;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
