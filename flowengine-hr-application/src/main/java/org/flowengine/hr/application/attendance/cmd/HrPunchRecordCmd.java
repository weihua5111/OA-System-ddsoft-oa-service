package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 打卡记录新增/修改入参（前端 HrPunchRecord，types/api/hr/attendance.ts L36-42）。
 * 20261117-chenweihua：契约 time 字段映射实体 punchTime 列（time 为 SQL 类型名）；
 * 'YYYY-MM-DD HH:mm[:ss]' 字符串透传，服务层经 normalizeDatetime 归一（秒补 :00）；
 * userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrPunchRecordCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 打卡时刻 YYYY-MM-DD HH:mm[:ss]（契约 time，创建必填） */
    private String time;

    /** 打卡来源：manual 手工补登 / import 导入 / device 设备（缺省 manual，页面补登口径） */
    private String source;

    /** 备注（如：外勤补登） */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
