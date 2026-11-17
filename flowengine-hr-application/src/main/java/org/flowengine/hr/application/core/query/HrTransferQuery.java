package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 异动单列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：status 映射实体 approvalStatus 列。
 */
@Data
@Accessors(chain = true)
public class HrTransferQuery {

    /** 员工 id */
    private Long userId;

    /** 单据状态（映射 approval_status） */
    private String status;
}