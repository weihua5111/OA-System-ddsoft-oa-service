package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 薪资沿革列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：userId/sourceDoc 精确。
 */
@Data
@Accessors(chain = true)
public class HrSalaryHistoryQuery {

    /** 员工 id */
    private Long userId;

    /** 来源单据标识 */
    private String sourceDoc;
}