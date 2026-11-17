package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 离职单列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：status 映射实体 approvalStatus 列。
 */
@Data
@Accessors(chain = true)
public class HrOffboardingQuery {

    /** 员工 id */
    private Long userId;

    /** 离职类型（精确） */
    private String type;

    /** 单据状态（映射 approval_status） */
    private String status;
}