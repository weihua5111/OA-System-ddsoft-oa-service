package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 激励政策列表查询条件（契约 04 卷通用资源 incentivePolicy / 附录 A.49，company 档）。
 * 20261116-chenweihua：公司档无归属收敛。
 */
@Data
@Accessors(chain = true)
public class FePartnerIncentivePolicyQuery {

    /** 关键字：政策名称模糊 */
    private String keyword;

    /** 政策类型精确：rebate / mdf / spif / ship_debit / price_protection */
    private String type;

    /** 状态精确：draft / active / paused / expired */
    private String status;

    /** 期间精确 yyyy-MM */
    private String period;

    /** 排序字段（白名单：name/type/period/status/budget/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}
