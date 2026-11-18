package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 考勤组新增/修改入参（前端 HrAttendanceGroup，types/api/hr/attendance.ts L19-27）。
 * 20261117-chenweihua：memberIds/deptIds 是 JSON 整块 text（String 透传，照 B0 attachments 口径）；
 * kind 白名单 fixed/scheduled/free；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrAttendanceGroupCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 考勤组名称（创建必填） */
    private String name;

    /** 考勤制度：fixed 固定班 / scheduled 排班 / free 自由工时（缺省 fixed） */
    private String kind;

    /** 组内成员 user_id 数组 JSON 文本（缺省 []） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String memberIds;

    /** 覆盖部门 dept_id 数组 JSON 文本（缺省 []） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String deptIds;

    /** 默认班次 hr_shift.id */
    private Long shiftId;

    /** 是否允许加班（缺省 false） */
    private Boolean overtimeEnabled;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
