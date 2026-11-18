package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 提醒新增/修改入参（前端 HrReminder，core.ts）。
 * 20261117-chenweihua：text 映射实体 content 列（避开 SQL 保留字）；
 * kind/userId 创建后不可迁移；修改主要是 handled 标记与内容订正；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrReminderCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 提醒类型：birthday / anniversary / regular / contract / certificate / retire（创建必填，不可修改） */
    private String kind;

    /** 关联员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 员工姓名（冗余展示） */
    private String userName;

    /** 到期/触发日期 yyyy-MM-dd */
    private String dueDate;

    /** 提醒内容（契约 text 字段，映射 content 列） */
    private String text;

    /** 是否已处理（缺省 false） */
    private Boolean handled;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}