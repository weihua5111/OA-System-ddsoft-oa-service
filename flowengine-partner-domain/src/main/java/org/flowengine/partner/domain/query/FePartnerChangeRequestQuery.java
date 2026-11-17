package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 变更申请列表查询条件（契约 05 卷 §5.9 change 读面 / 附录 A.100.21，真源 demo/change.ts）。
 * 20261116-chenweihua：partnerId/type/status/impact/keyword 过滤；默认排序 submittedAt DESC → id ASC（DB 分页）。
 */
@Data
@Accessors(chain = true)
public class FePartnerChangeRequestQuery {

    /** 关联伙伴主档 id 精确 */
    private Long partnerId;

    /** 类型精确：info/ecn */
    private String type;

    /** 状态精确：pending/approved/rejected/implemented */
    private String status;

    /** 影响程度精确：low/medium/high */
    private String impact;

    /** 关键字：变更单号 / 标题 / 原因模糊（OR） */
    private String keyword;

    /** 排序字段（白名单：changeNo/submittedAt/approvedAt/implementedAt/status/impact/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}