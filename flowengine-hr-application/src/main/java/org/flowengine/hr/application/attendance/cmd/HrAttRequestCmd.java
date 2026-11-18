package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 考勤单据新增/修改入参（前端 HrAttRequest，types/api/hr/attendance.ts L75-87）。
 * 20261117-chenweihua：五类单据 leave/businessTrip/outing/overtime/punchFix 统一；
 * startTime/endTime 'YYYY-MM-DD HH:mm[:ss]' 字符串透传（服务层 normalizeDatetime 归一）；
 * hours 服务端经 requestHours 计算落库、overtimeRate 生效以 dayKind 实时推导（T5）、
 * 单据审批字段（status/processInstanceId/approvedBy/approvedTime/approvalComment）服务端维护，均不接受入参；
 * userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrAttRequestCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 单据类型：leave / businessTrip / outing / overtime / punchFix（创建必填） */
    private String kind;

    /** 申请人 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 假期类型 hr_leave_type.id（仅请假单据携带） */
    private Long leaveTypeId;

    /** 开始时刻 YYYY-MM-DD HH:mm[:ss]（补卡单=补卡时刻，创建必填） */
    private String startTime;

    /** 结束时刻（补卡单服务端置为与 startTime 相同） */
    private String endTime;

    /** 事由 */
    private String reason;

    /** 工作代理人 sys_user.user_id（可空） */
    private Long agentId;

    /** 是否转调休（仅休息日 2 倍可选；法定假 3 倍禁转调休，生效裁决 T5；缺省 false） */
    private Boolean compensatory;

    /** 附件 JSON 文本 [{name, url}]，整块透传（缺省 []） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
