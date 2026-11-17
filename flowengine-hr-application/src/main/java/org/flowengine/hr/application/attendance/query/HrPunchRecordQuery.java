package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 打卡记录列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：时间窗查询走仓储 selectByUserDateRange（T5 聚合用），分页过滤仅 userId/source。
 */
@Data
@Accessors(chain = true)
public class HrPunchRecordQuery {

    /** 员工 id（精确） */
    private Long userId;

    /** 打卡来源：manual / import / device（精确） */
    private String source;
}
