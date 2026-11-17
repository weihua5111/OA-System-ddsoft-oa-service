package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 审核计划列表查询条件（契约 05 卷 §5.7 audit 族读面补充 / 附录 A.100.16）。
 * 20261116-chenweihua：audit 三表无 owner_id/dept_id 列，不做 owner 三档收敛（契约 §5.7 未定义读面）。
 */
@Data
@Accessors(chain = true)
public class FePartnerAuditPlanQuery {

    /** 被审核伙伴主档 id 精确 */
    private Long partnerId;

    /** 状态精确：planned/in_progress/completed/cancelled */
    private String status;

    /** 审核类型精确：onsite/document/special */
    private String type;

    /** 关键字：审核编号 / 审核范围模糊（OR） */
    private String keyword;

    /** 排序字段（白名单：auditNo/plannedDate/actualDate/status/score/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}