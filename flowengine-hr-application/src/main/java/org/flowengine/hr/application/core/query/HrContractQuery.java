package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 合同列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：status 是前端单据状态词汇，映射实体 approvalStatus 列。
 */
@Data
@Accessors(chain = true)
public class HrContractQuery {

    /** 员工 id */
    private Long userId;

    /** 合同类型（精确） */
    private String type;

    /** 合同状态：active / expiring / expired / terminated / renewed */
    private String contractStatus;

    /** 单据状态：draft / pending / approved / rejected / cancelled / effected（映射 approval_status） */
    private String status;
}