package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 班次列表查询条件（对齐仓储 selectPage 过滤能力：name 模糊）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrShiftQuery {

    /** 班次名称（模糊） */
    private String name;
}
