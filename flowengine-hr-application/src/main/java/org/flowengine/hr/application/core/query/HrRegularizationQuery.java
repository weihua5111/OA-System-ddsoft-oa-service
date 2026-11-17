package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 转正单列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：status 映射实体 approvalStatus 列。
 */
@Data
@Accessors(chain = true)
public class HrRegularizationQuery {

    /** 员工 id */
    private Long userId;

    /** 转正后职级 id */
    private Long newLevelId;

    /** 单据状态（映射 approval_status） */
    private String status;
}