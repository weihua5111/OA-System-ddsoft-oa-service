package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 提醒列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：userName 模糊，其余精确。
 */
@Data
@Accessors(chain = true)
public class HrReminderQuery {

    /** 提醒类型 */
    private String kind;

    /** 关联员工 id */
    private Long userId;

    /** 员工姓名（模糊） */
    private String userName;

    /** 是否已处理 */
    private Boolean handled;
}