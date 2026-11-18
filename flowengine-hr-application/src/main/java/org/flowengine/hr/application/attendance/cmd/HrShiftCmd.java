package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 班次新增/修改入参（前端 HrShift，types/api/hr/attendance.ts L7-17）。
 * 20261117-chenweihua：上下班/休息时刻 'HH:mm' 无秒字符串原样透传（schema varchar(8) 口径）；
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrShiftCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 班次名称（创建必填） */
    private String name;

    /** 上班时间 HH:mm（创建必填） */
    private String workStart;

    /** 下班时间 HH:mm（创建必填） */
    private String workEnd;

    /** 弹性分钟数（缺省 0） */
    private Integer flexMinutes;

    /** 休息开始 HH:mm（可空=无午休） */
    private String breakStart;

    /** 休息结束 HH:mm（可空=无午休） */
    private String breakEnd;

    /** 迟到判定阈值分钟（缺省 0） */
    private Integer lateThreshold;

    /** 早退判定阈值分钟（缺省 0） */
    private Integer earlyThreshold;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
