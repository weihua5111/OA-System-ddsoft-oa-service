package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 考勤单据列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：status 是前端单据状态词汇（HrDocBase.status），映射实体 approvalStatus 列。
 */
@Data
@Accessors(chain = true)
public class HrAttRequestQuery {

    /** 单据类型：leave / businessTrip / outing / overtime / punchFix（精确） */
    private String kind;

    /** 申请人 id（精确） */
    private Long userId;

    /** 假期类型 id（精确） */
    private Long leaveTypeId;

    /** 单据状态：draft / pending / approved / rejected / cancelled / effected（映射 approval_status） */
    private String status;
}
