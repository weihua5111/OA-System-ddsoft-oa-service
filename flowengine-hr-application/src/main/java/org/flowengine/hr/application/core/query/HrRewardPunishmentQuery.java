package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 奖惩单列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：status 映射实体 approvalStatus 列。
 */
@Data
@Accessors(chain = true)
public class HrRewardPunishmentQuery {

    /** 员工 id */
    private Long userId;

    /** 奖惩类别：reward / punishment */
    private String kind;

    /** 奖惩细类（精确） */
    private String category;

    /** 单据状态（映射 approval_status） */
    private String status;
}