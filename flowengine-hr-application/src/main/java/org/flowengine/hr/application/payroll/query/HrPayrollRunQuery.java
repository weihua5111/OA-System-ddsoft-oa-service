package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 薪酬核算单列表查询条件（对齐仓储 selectPage 过滤能力，字符串 isNotBlank 精确）。
 * 20261117-chenweihua：只读资源（写经 T5 核算服务）；scopeDeptIds JSON 整块列不作分页过滤。
 */
@Data
@Accessors(chain = true)
public class HrPayrollRunQuery {

    /** 核算月份 yyyy-MM（精确；空白不过滤） */
    private String month;

    /** 状态机 draft/calculated/approved/paid/archived（精确） */
    private String status;

    /** 审批流程实例 id（精确；审批预留） */
    private String processInstanceId;
}
